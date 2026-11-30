package com.klyx.ui.workspace

import java.awt.GraphicsEnvironment

// SweetLine 0.1.7 bypasses the AWT event thread in headless mode. Its background
// initialization can then access the native session concurrently with disposal.
internal actual val supportsEditorHighlighting = !GraphicsEnvironment.isHeadless()
