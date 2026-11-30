package com.klyx.core.action

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.Serializable

@Serializable
private data class Echo(val value: String?) : ResultAction<String?>

class ActionDispatcherTest : FunSpec({
    test("each execution returns its handler result, including after decoding") {
        val scope = CoroutineScope(currentCoroutineContext() + SupervisorJob())
        try {
            val actions = ActionDispatcher(scope)
            val registration = actions.register(Echo::class, Echo.serializer()) { it.value }
            val first = actions.dispatchAsync(Echo("first"))
            val second = actions.dispatchAsync(Echo("second"))

            second.await() shouldBe "second"
            first.await() shouldBe "first"
            actions.execute(Echo(null)) shouldBe null
            actions.execute(actions.decode(actions.encode(Echo("encoded")))) shouldBe "encoded"

            registration.unregister()
            actions.isRegistered(Echo::class) shouldBe false
        } finally {
            scope.cancel()
        }
    }
})
