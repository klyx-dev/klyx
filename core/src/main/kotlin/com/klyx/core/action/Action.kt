package com.klyx.core.action

import com.klyx.core.Disposable
import kotlin.reflect.KClass

/**
 * An action whose handler produces a value of type [R].
 */
interface ResultAction<R>

interface Action : ResultAction<Unit>

data class ActionMeta(
    val id: String,
    val title: String,
    val category: String = "General",
    val description: String? = null,
    val defaultShortcut: String? = null,
    val keywords: List<String> = emptyList(),
    val icon: String? = null,
)

data class RegisteredAction(
    val meta: ActionMeta,
    val invoke: () -> Unit,
)

fun interface Registration : Disposable {
    fun unregister()

    override fun dispose() = unregister()
}

class ActionException(val action: ResultAction<*>, cause: Throwable) :
    RuntimeException("Action $action failed: ${cause.message}", cause)

class ActionNotRegisteredException(val type: KClass<*>) :
    IllegalStateException("No handler registered for ${type.simpleName}")
