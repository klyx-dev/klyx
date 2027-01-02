package com.klyx.v2.workspace

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.itsvks.haumea.editor.EditorState
import com.klyx.core.io.FileRef

class EditorTab(
    val id: String,
    val title: String,
    val file: FileRef?,
    val state: EditorState,
    val isReadOnly: Boolean = false,
    isPreview: Boolean = false,
    savedRevision: Int = state.revision,
) : AutoCloseable {

    var savedRevision by mutableIntStateOf(savedRevision)
        private set

    var isPreview by mutableStateOf(isPreview)
        private set

    val isDirty: Boolean
        get() = state.revision != savedRevision

    fun promote() {
        isPreview = false
    }

    fun markSaved(revision: Int = state.revision) {
        savedRevision = revision
    }

    fun commitBaseline(revision: Int = state.revision) {
        state.setVcsBaselineText(state.text)
        markSaved(revision)
    }

    override fun close() {
        state.close()
    }
}
