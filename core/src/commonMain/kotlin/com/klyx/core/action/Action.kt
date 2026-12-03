package com.klyx.core.action

import kotlin.reflect.KClass

/** An action whose handler produces a value of type [R]. */
interface ResultAction<R>

interface Action : ResultAction<Unit>

fun interface Registration {
    fun unregister()
}

class ActionException(val action: ResultAction<*>, cause: Throwable) :
    RuntimeException("Action $action failed: ${cause.message}", cause)

class ActionNotRegisteredException(val type: KClass<*>) :
    IllegalStateException("No handler registered for ${type.simpleName}")
