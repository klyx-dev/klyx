package com.klyx.editor

import io.github.lumkit.sweeteditor.TextRange

fun TextRange.inDocumentOrder(): TextRange {
    return if (start.line > end.line || (start.line == end.line && start.column > end.column)) {
        TextRange(end, start)
    } else {
        this
    }
}
