@file:OptIn(ExperimentalAtomicApi::class)

package com.klyx.core.action

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import com.klyx.core.App
import kotlinx.coroutines.CancellationException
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
import kotlin.experimental.ExperimentalTypeInference
import kotlin.reflect.KClass

val LocalActions = staticCompositionLocalOf { App.global.actions }

class ActionDispatcher(parentScope: CoroutineScope) : ActionContext {

    private val scope = CoroutineScope(
        parentScope.coroutineContext + SupervisorJob(parentScope.coroutineContext[Job])
    )

    override val dispatcher get() = this

    private class Entry<A : ResultAction<R>, R>(
        val type: KClass<A>,
        val serializer: KSerializer<A>,
        val handler: ResultActionHandler<A, R>
    ) {
        fun registerSerializer(builder: PolymorphicModuleBuilder<ResultAction<*>>) {
            builder.subclass(type, serializer)
        }
    }

    private class State(val entries: Map<KClass<*>, Entry<*, *>>) {
        val json: Json by lazy {
            Json {
                serializersModule = SerializersModule {
                    polymorphic(ResultAction::class) {
                        for (entry in entries.values) {
                            entry.registerSerializer(this)
                        }
                    }
                }
            }
        }
    }

    private val state = AtomicReference(State(emptyMap()))

    fun isRegistered(type: KClass<*>) = type in state.load().entries

    fun <A : ResultAction<R>, R> register(
        type: KClass<A>,
        serializer: KSerializer<A>,
        handler: ResultActionHandler<A, R>,
    ): Registration {
        val entry = Entry(type, serializer, handler)
        state.update { s ->
            check(type !in s.entries) { "Action ${type.simpleName} is already registered" }
            State(s.entries + (type to entry))
        }
        return Registration {
            state.update { s -> if (s.entries[type] === entry) State(s.entries - type) else s }
        }
    }

    @IgnorableReturnValue
    suspend fun <R> execute(action: ResultAction<R>): R {
        // Registration ties each concrete action class to its handler and result type.
        @Suppress("UNCHECKED_CAST")
        val entry = state.load().entries[action::class] as Entry<ResultAction<R>, R>?
            ?: throw ActionNotRegisteredException(action::class)

        return try {
            with(entry.handler) { handle(action) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            throw ActionException(action, e)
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
internal inline fun <reified A : ResultAction<*>> defaultAction(): A = Json.decodeFromString(serializer<A>(), "{}")

@IgnorableReturnValue
inline fun <reified A : Action> ActionDispatcher.register(handler: ActionHandler<A>) =
    register(A::class, serializer<A>(), handler)

inline fun <reified A : ResultAction<*>> ActionDispatcher.dispatch(): Job = dispatch(defaultAction<A>())

suspend inline fun <reified A : Action> ActionDispatcher.execute() = execute(defaultAction<A>())

/** Runs the action in the caller's coroutine and returns the handler's result. */
@IgnorableReturnValue
suspend fun <R> executeAction(action: ResultAction<R>): R = App.global.actions.execute(action)

/** Starts the action in the dispatcher scope. Await the returned deferred for its result. */
fun <R> dispatchActionAsync(action: ResultAction<R>): Deferred<R> = App.global.actions.dispatchAsync(action)

/** Starts the action in the dispatcher scope and returns a job for cancellation or joining. */
@IgnorableReturnValue
fun dispatchAction(action: ResultAction<*>): Job = App.global.actions.dispatch(action)

inline fun <reified A : ResultAction<*>> action(): () -> Unit = action(defaultAction<A>())

fun action(action: ResultAction<*>): () -> Unit = { dispatchAction(action) }

@IgnorableReturnValue
fun callAction(action: ResultAction<*>): Job = dispatchAction(action)

fun <T> actionWith(transform: (T) -> ResultAction<*>): (T) -> Unit =
    { value -> dispatchAction(transform(value)) }

@OptIn(ExperimentalTypeInference::class)
@IgnorableReturnValue
@OverloadResolutionByLambdaReturnType
inline fun <reified A : Action> action(handler: ActionHandler<A>): Registration =
    App.global.actions.register(handler)

inline fun <reified A : ResultAction<R>, R> resultAction(handler: ResultActionHandler<A, R>): Registration =
    App.global.actions.register(A::class, serializer<A>(), handler)

@Composable
inline fun <reified A : Action> OnAction(noinline handler: suspend ActionContext.(A) -> Unit) {
    val current by rememberUpdatedState(handler)
    DisposableEffect(Unit) {
        val registration = action<A> { a -> current(this, a) }
        onDispose { registration.unregister() }
    }
}

@IgnorableReturnValue
fun ResultAction<*>.dispatch(): Job = dispatchAction(this)

fun <R> ResultAction<R>.dispatchAsync(): Deferred<R> = dispatchActionAsync(this)

@IgnorableReturnValue
suspend fun <R> ResultAction<R>.execute(): R = executeAction(this)
