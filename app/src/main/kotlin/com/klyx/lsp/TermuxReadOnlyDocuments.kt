package com.klyx.lsp

import com.klyx.runtime.document.ReadOnlyDocumentPolicy
import io.github.vinceglb.filekit.PlatformFile
import org.koin.core.annotation.Single

@Single
class TermuxReadOnlyDocuments : ReadOnlyDocumentPolicy {
    override fun isReadOnly(file: PlatformFile) = termuxSnapshotSource(file) != null
}
