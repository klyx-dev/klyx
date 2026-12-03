package com.klyx.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope

internal object WorkspaceSceneStrategy : SceneStrategy<Screen> {
    override fun SceneStrategyScope<Screen>.calculateScene(entries: List<NavEntry<Screen>>): Scene<Screen> {
        return WorkspaceScene(entries)
    }
}

private data class WorkspaceScene(override val entries: List<NavEntry<Screen>>) : Scene<Screen> {
    override val key = entries.last().contentKey
    override val previousEntries = entries.dropLast(1)

    override val content: @Composable () -> Unit = {
        // Both scenes include the workspace so NavDisplay can move its existing composition
        // into the incoming scene when Back reveals the editor.
        Layout(content = {
            Box(Modifier.fillMaxSize()) {
                entries.first().Content()
            }

            if (entries.size > 1) {
                Box(Modifier.fillMaxSize()) {
                    entries.last().Content()
                }
            }
        }) { measurables, constraints ->
            val visible = measurables.map { it.measure(constraints) }.last()
            layout(visible.width, visible.height) { visible.place(0, 0) }
        }
    }
}
