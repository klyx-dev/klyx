package com.klyx.runtime.workspace

import androidx.compose.runtime.Immutable

@Immutable
data class Document(
    val id: DocumentId,
    val name: String,
    val location: DocumentLocation,
)

fun Document.isVisibleIn(activeProjectId: ProjectId?): Boolean = when (location) {
    is DocumentLocation.Project -> location.projectId == activeProjectId
    else -> true
}
