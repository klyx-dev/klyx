package com.klyx.ui.utils

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

fun <T> ViewModel.state(
    flow: Flow<T>,
    initialValue: T
): StateFlow<T> = flow.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = initialValue
)

inline fun <T, R> ViewModel.derivedState(
    source: StateFlow<T>,
    initialValue: R,
    crossinline transform: suspend (T) -> R
): StateFlow<R> = state(
    flow = source.map(transform),
    initialValue = initialValue
)

fun <T, R> ViewModel.derivedState(
    source: StateFlow<T>,
    transform: (T) -> R
): StateFlow<R> = state(
    flow = source.map(transform),
    initialValue = transform(source.value)
)

fun <T1, T2, R> ViewModel.derivedState(
    first: StateFlow<T1>,
    second: StateFlow<T2>,
    transform: (T1, T2) -> R
): StateFlow<R> = state(
    flow = combine(first, second, transform),
    initialValue = transform(first.value, second.value)
)
