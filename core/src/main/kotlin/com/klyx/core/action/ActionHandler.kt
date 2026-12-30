package com.klyx.core.action

fun interface ResultActionHandler<A : ResultAction<R>, R> {
    suspend fun ActionContext.handle(action: A): R
}

typealias ActionHandler<A> = ResultActionHandler<A, Unit>
