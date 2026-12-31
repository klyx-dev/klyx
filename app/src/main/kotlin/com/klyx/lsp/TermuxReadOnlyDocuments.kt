package com.klyx.lsp

import com.klyx.runtime.document.ReadOnlyDocumentPolicy
import com.klyx.core.io.FileRef
import org.koin.core.annotation.Single

@Single
class TermuxReadOnlyDocuments : ReadOnlyDocumentPolicy {
    override fun isReadOnly(file: FileRef) = termuxSnapshotSource(file) != null
}
