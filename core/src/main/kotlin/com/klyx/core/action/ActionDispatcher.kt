@file:OptIn(ExperimentalAtomicApi::class)

package com.klyx.core.action

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import com.klyx.core.App
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.serialization.KSerializer
import kotlinx.serialization.PolymorphicSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.PolymorphicModuleBuilder
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.serializer
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.update
import kotlin.reflect.KClass

val LocalActions = staticCompositionLocalOf { App.global.actions }

class ActionDispatcher(
    parentScope: CoroutineScope,
    private val onError: (Throwable) -> Unit = {},
) : ActionContext {

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        onError(throwable)
    }

    private val scope = CoroutineScope(
        parentScope.coroutineContext +
                SupervisorJob(parentScope.coroutineContext[Job]) +
                exceptionHandler
    )

    override val dispatcher: ActionDispatcher get() = this

    private class Entry<A : ResultAction<R>, R>(
        val type: KClass<A>,
        val serializer: KSerializer<A>,
        val handler: ResultActionHandler<A, R>,
        val meta: ActionMeta?,
    ) {
        fun registerSerializer(builder: PolymorphicModuleBuilder<ResultAction<*>>) {
            builder.subclass(type, serializer)
        }
    }

    private class State(val entries: Map<KClass<*>, List<Entry<*, *>>>) {
        val json: Json by lazy {
            Json {
                ignoreUnknownKeys = true
                serializersModule = SerializersModule {
                    polymorphic(ResultAction::class) {
                        for (stack in entries.values) {
                            stack.lastOrNull()?.registerSerializer(this)
                        }
                    }
                }
            }
        }
    }

    private val state = AtomicReference(State(emptyMap()))

    fun isRegistered(type: KClass<*>): Boolean =
        state.load().entries[type].isNullOrEmpty().not()

    fun <A : ResultAction<R>, R> register(
        type: KClass<A>,
        serializer: KSerializer<A>,
        meta: ActionMeta? = null,
        handler: ResultActionHandler<A, R>,
    ): Registration {
        val entry = Entry(type, serializer, handler, meta)
        state.update { s ->
            val current = s.entries[type].orEmpty()
            State(s.entries + (type to (current + entry)))
        }
        return Registration {
            state.update { s ->
                val current = s.entries[type] ?: return@update s
                val updated = current.filterNot { it === entry }
                val nextMap = if (updated.isEmpty()) s.entries - type else s.entries + (type to updated)
                State(nextMap)
            }
        }
    }

    fun registeredActions(): List<RegisteredAction> =
        state.load().entries.values.mapNotNull { stack ->
            val entry = stack.lastOrNull() ?: return@mapNotNull null
            val meta = entry.meta ?: return@mapNotNull null
            RegisteredAction(
                meta = meta,
                invoke = {
                    dispatch(Json.decodeFromString(entry.serializer, "{}"))
                },
            )
        }

    @Suppress("UNCHECKED_CAST")
    @IgnorableReturnValue
    suspend fun <R> execute(action: ResultAction<R>): R {
        val entry = state.load()
            .entries[action::class]?.lastOrNull() as Entry<ResultAction<R>, R>?
            ?: throw ActionNotRegisteredException(action::class)

        return try {
            with(entry.handler) { handle(action) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            val wrapped = ActionException(action, e)
            onError(wrapped)
            throw wrapped
        }
    }

    @IgnorableReturnValue
    fun dispatch(action: ResultAction<*>): Job = scope.launch { execute(action) }

    fun <R> dispatchAsync(action: ResultAction<R>): Deferred<R> = scope.async { execute(action) }

    fun encode(action: ResultAction<*>): String =
        state.load().json.encodeToString(PolymorphicSerializer(ResultAction::class), action)

    fun decode(raw: String): ResultAction<*> =
        state.load().json.decodeFromString(PolymorphicSerializer(ResultAction::class), raw)

    @IgnorableReturnValue
    fun dispatch(raw: String): Job = dispatch(decode(raw))
}

@PublishedApi
internal inline fun <reified A : ResultAction<*>> ActionDispatcher.defaultAction(): A =
    Json.decodeFromString(serializer<A>(), "{}")

@IgnorableReturnValue
inline fun <reified A : Action> ActionDispatcher.register(
    meta: ActionMeta? = null,
    handler: ActionHandler<A>,
): Registration = register(A::class, serializer<A>(), meta, handler)

@IgnorableReturnValue
inline fun <reified A : ResultAction<R>, R> ActionDispatcher.registerResult(
    meta: ActionMeta? = null,
    handler: ResultActionHandler<A, R>,
): Registration = register(A::class, serializer<A>(), meta, handler)

inline fun <reified A : ResultAction<*>> ActionDispatcher.dispatch(): Job =
    dispatch(defaultAction<A>())

suspend inline fun <reified A : Action> ActionDispatcher.execute() =
    execute(defaultAction<A>())

@Composable
inline fun <reified A : Action> OnAction(
    meta: ActionMeta? = null,
    noinline handler: suspend ActionContext.(A) -> Unit,
) {
    val dispatcher = LocalActions.current
    val current by rememberUpdatedState(handler)
    DisposableEffect(dispatcher, meta) {
        val registration = dispatcher.register(A::class, serializer<A>(), meta) { a ->
            current(this, a)
        }
        onDispose { registration.unregister() }
    }
}

@IgnorableReturnValue
fun ResultAction<*>.dispatch(): Job = App.global.actions.dispatch(this)

fun <R> ResultAction<R>.dispatchAsync(): Deferred<R> = App.global.actions.dispatchAsync(this)

@IgnorableReturnValue
suspend fun <R> ResultAction<R>.execute(): R = App.global.actions.execute(this)

inline fun <reified A : Action> action(
    meta: ActionMeta? = null,
    handler: ActionHandler<A>,
): Registration = App.global.actions.register(meta, handler)

inline fun <reified A : ResultAction<R>, R> resultAction(
    meta: ActionMeta? = null,
    handler: ResultActionHandler<A, R>,
): Registration = App.global.actions.registerResult(meta, handler)
