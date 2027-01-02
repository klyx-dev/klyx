package com.klyx.v2.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itsvks.haumea.editor.CodeEditor
import com.itsvks.haumea.editor.EditorState
import com.itsvks.haumea.editor.FindReplaceBar
import com.itsvks.haumea.language.Language
import com.klyx.core.resources.FontOption
import com.klyx.core.settings.SettingsStore
import com.klyx.v2.editor.toEditorColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import kotlin.time.Duration.Companion.milliseconds
import com.itsvks.haumea.editor.settings.EditorSettings as HaumeaEditorSettings

private const val MaxLogLines = 1500
private val FlushInterval = 250.milliseconds

@Composable
fun LogsSettingsPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    val settingsStore: SettingsStore = koinInject()
    val settings by settingsStore.settings.collectAsState()
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val isDark = colors.surface.luminance() < 0.5f

    val fontFamily = FontOption.fromId(settings.editor.font.family).family()
    val editorColors = remember(colors, isDark) {
        colors.toEditorColors(isDark = isDark, highlightCurrentLine = false)
    }
    val logPalette = remember(colors, isDark) {
        colors.toLogPalette(isDark = isDark)
    }
    val logStyler = remember(logPalette) {
        logcatLineStyler(logPalette)
    }

    var filter by remember { mutableStateOf(LogLevelFilter.All) }
    var isLive by remember { mutableStateOf(true) }
    var followTail by remember { mutableStateOf(true) }
    var wordWrap by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var showOptionsSheet by remember { mutableStateOf(false) }
    var visibleLineCount by remember { mutableIntStateOf(0) }
    var bufferedLineCount by remember { mutableIntStateOf(0) }
    var clearToken by remember { mutableIntStateOf(0) }
    var suppressAutoPause by remember { mutableStateOf(false) }
    var lastHorizontalScrollMs by remember { mutableLongStateOf(0L) }

    val editorSettings = remember(fontFamily, wordWrap) {
        HaumeaEditorSettings(
            fontSize = 11.sp,
            minFontSize = 8.sp,
            maxFontSize = 24.sp,
            fontFamily = fontFamily,
            lineHeightMultiplier = 1.35f,
            wordWrap = wordWrap,
            showLineNumbers = wordWrap,
            pinLineNumbers = false,
            showFoldingControls = false,
            autoFoldEnabled = false,
            showIndentGuides = false,
            rainbowBrackets = false,
            matchBrackets = false,
            autoDetectUrls = true,
            pinchZoomEnabled = true,
            showScrollbars = true,
            scrollBeyondLastLine = true,
        )
    }

    val editorState = remember {
        EditorState(
            initialText = "",
            language = Language.PlainText,
            styler = logStyler,
            settings = editorSettings,
            readOnly = true,
        )
    }

    DisposableEffect(editorState) {
        onDispose { editorState.close() }
    }

    LaunchedEffect(editorState, editorSettings) {
        editorState.updateSettings(editorSettings)
    }

    LaunchedEffect(editorState, logStyler) {
        editorState.setStyler(logStyler)
    }

    val buffer = remember { ArrayDeque<LogcatLine>(MaxLogLines) }
    val pendingLines = remember { ArrayDeque<LogcatLine>() }
    var needsFullRebuild by remember { mutableStateOf(false) }
    var lastLevel by remember { mutableStateOf('I') }
    val followRef = rememberUpdatedState(followTail)
    val liveRef = rememberUpdatedState(isLive)
    val filterRef = rememberUpdatedState(filter)
    val scope = rememberCoroutineScope()

    fun buildFilteredText(): Pair<String, Int> {
        var count = 0
        val activeFilter = filterRef.value
        val text = buildString {
            for (entry in buffer) {
                if (entry.matches(activeFilter)) {
                    if (count > 0) append('\n')
                    append(entry.raw)
                    count++
                }
            }
        }
        return text to count
    }

    suspend fun scrollToBottom(preserveHorizontal: Boolean = true) {
        val savedX = if (preserveHorizontal) editorState.scrollX else 0f
        suppressAutoPause = true
        try {
            withFrameNanos { }
            editorState.setScrollPosition(x = savedX, y = editorState.maxScrollY)
            editorState.scrollToBottom()
        } finally {
            suppressAutoPause = false
        }
    }

    suspend fun rebuildEditorText(
        forceScrollToBottom: Boolean = false,
        resetHorizontal: Boolean = false,
    ) {
        val savedX = if (resetHorizontal) 0f else editorState.scrollX
        val savedY = editorState.scrollY
        val [text, count] = buildFilteredText()
        visibleLineCount = count
        bufferedLineCount = 0
        val shouldScrollToBottom = (forceScrollToBottom || followRef.value) && count > 0

        suppressAutoPause = true
        try {
            editorState.setText(text, preservePosition = !forceScrollToBottom)
            withFrameNanos { }
            if (shouldScrollToBottom) {
                editorState.setScrollPosition(x = savedX, y = editorState.maxScrollY)
                editorState.scrollToBottom()
            } else if (count > 0) {
                editorState.setScrollPosition(x = savedX, y = savedY)
            }
        } finally {
            suppressAutoPause = false
        }
    }

    suspend fun flushPendingLines(force: Boolean = false) {
        if (!force && !followRef.value) {
            return
        }
        if (!force && SystemClock.uptimeMillis() - lastHorizontalScrollMs < 800L) {
            return
        }
        if (needsFullRebuild) {
            needsFullRebuild = false
            pendingLines.clear()
            rebuildEditorText(forceScrollToBottom = followRef.value)
            return
        }
        if (pendingLines.isEmpty()) {
            bufferedLineCount = 0
            return
        }

        val activeFilter = filterRef.value
        val chunk = StringBuilder()
        var added = 0
        while (pendingLines.isNotEmpty()) {
            val line = pendingLines.removeFirst()
            if (line.matches(activeFilter)) {
                if (visibleLineCount > 0 || added > 0) chunk.append('\n')
                chunk.append(line.raw)
                added++
            }
        }
        bufferedLineCount = 0
        if (added == 0) return

        val savedX = editorState.scrollX
        val savedY = editorState.scrollY
        val shouldFollow = followRef.value
        visibleLineCount += added

        suppressAutoPause = true
        try {
            editorState.appendText(
                text = chunk.toString(),
                allowWhenReadOnly = true,
                preserveCursor = !shouldFollow,
                recordUndo = false,
            )
            withFrameNanos { }
            if (shouldFollow) {
                editorState.setScrollPosition(x = savedX, y = editorState.maxScrollY)
                editorState.scrollToBottom()
            } else {
                editorState.setScrollPosition(x = savedX, y = savedY)
            }
        } finally {
            suppressAutoPause = false
        }
    }

    LaunchedEffect(editorState) {
        snapshotFlow { editorState.scrollX }.collect {
            if (!suppressAutoPause) {
                lastHorizontalScrollMs = SystemClock.uptimeMillis()
            }
        }
    }

    LaunchedEffect(editorState) {
        snapshotFlow { editorState.scrollY }.collect {
            if (!suppressAutoPause && followRef.value && editorState.viewportHeightPx > 0 && !editorState.isAtBottom()) {
                followTail = false
            }
        }
    }

    LaunchedEffect(clearToken) {
        if (clearToken > 0) {
            buffer.clear()
            pendingLines.clear()
            needsFullRebuild = false
            visibleLineCount = 0
            bufferedLineCount = 0
            suppressAutoPause = true
            try {
                editorState.setText("")
            } finally {
                suppressAutoPause = false
            }
        }
    }

    LaunchedEffect(filter) {
        pendingLines.clear()
        needsFullRebuild = false
        rebuildEditorText(
            forceScrollToBottom = followRef.value,
            resetHorizontal = true,
        )
    }

    LaunchedEffect(Unit) {
        val collectorJob = launch {
            streamProcessLogcat(initialLines = 500).collect { raw ->
                if (!liveRef.value) return@collect
                val parsed = parseLogcatLine(raw, fallbackLevel = lastLevel)
                lastLevel = parsed.level
                if (buffer.size >= MaxLogLines) {
                    val _ = buffer.removeFirst()
                    needsFullRebuild = true
                }
                buffer.addLast(parsed)
                pendingLines.addLast(parsed)
                if (!followRef.value && parsed.matches(filterRef.value)) {
                    bufferedLineCount++
                }
            }
        }

        try {
            while (true) {
                delay(FlushInterval)
                if (liveRef.value) {
                    flushPendingLines()
                }
            }
        } finally {
            collectorJob.cancel()
        }
    }

    val copyLogs: () -> Unit = {
        val [text, _] = buildFilteredText()
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText("Klyx logs", text))
        Toast.makeText(context, "Logs copied", Toast.LENGTH_SHORT).show()
    }

    Surface(
        color = colors.surfaceContainerLowest,
        modifier = modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircleHeaderButton(
                    icon = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                    contentDescription = "Back",
                    onClick = onBack,
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                ) {
                    Text(
                        text = "Logs",
                        style = typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isLive) logPalette.info else colors.onSurfaceVariant.copy(alpha = 0.5f),
                                ),
                        )
                        Text(
                            text = buildString {
                                append(if (isLive) "Live" else "Paused")
                                append(" · ")
                                append(visibleLineCount)
                                append(" lines")
                                if (bufferedLineCount > 0) {
                                    append(" · +")
                                    append(bufferedLineCount)
                                }
                            },
                            style = typography.labelSmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircleHeaderButton(
                        icon = Icons.Outlined.Search,
                        contentDescription = "Search logs",
                        onClick = {
                            showSearch = !showSearch
                            if (showSearch) {
                                scope.launch { flushPendingLines(force = true) }
                            } else {
                                editorState.clearSearch()
                            }
                        },
                    )
                    CircleHeaderButton(
                        icon = Icons.Outlined.Tune,
                        contentDescription = "Log options",
                        onClick = { showOptionsSheet = true },
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 12.dp),
            ) {
                SettingsSegmentedControl(
                    options = LogLevelFilter.entries,
                    selected = filter,
                    label = { it.label },
                    onSelect = { filter = it },
                )
            }

            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.35f))

            AnimatedVisibility(
                visible = showSearch,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                FindReplaceBar(
                    state = editorState,
                    colors = editorColors,
                    onClose = {
                        showSearch = false
                        editorState.clearSearch()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            CodeEditor(
                state = editorState,
                colors = editorColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
        }
    }

    LogOptionsSheet(
        visible = showOptionsSheet,
        isLive = isLive,
        followTail = followTail,
        wordWrap = wordWrap,
        onDismiss = { showOptionsSheet = false },
        onToggleLive = { isLive = it },
        onToggleFollow = { enabled ->
            followTail = enabled
            if (enabled) {
                scope.launch {
                    flushPendingLines(force = true)
                    if (visibleLineCount > 0) {
                        scrollToBottom(preserveHorizontal = true)
                    }
                }
            }
        },
        onToggleWordWrap = { wordWrap = it },
        onCopy = copyLogs,
        onClear = { clearToken++ },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LogOptionsSheet(
    visible: Boolean,
    isLive: Boolean,
    followTail: Boolean,
    wordWrap: Boolean,
    onDismiss: () -> Unit,
    onToggleLive: (Boolean) -> Unit,
    onToggleFollow: (Boolean) -> Unit,
    onToggleWordWrap: (Boolean) -> Unit,
    onCopy: () -> Unit,
    onClear: () -> Unit,
) {
    if (!visible) return

    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Expanded, SheetValue.Hidden),
    )
    val scope = rememberCoroutineScope()
    val dismissWithAnimation: (() -> Unit) -> Unit = { afterDismiss ->
        if (sheetState.targetValue != SheetValue.Hidden) {
            scope.launch {
                sheetState.hide()
            }.invokeOnCompletion {
                if (!sheetState.isVisible) {
                    onDismiss()
                    afterDismiss()
                }
            }
        }
    }
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = colors.onSurfaceVariant.copy(alpha = 0.4f))
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Log options",
                    style = typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    modifier = Modifier.align(Alignment.Center),
                )
                CircleHeaderButton(
                    icon = Icons.Outlined.Close,
                    contentDescription = "Close",
                    onClick = { dismissWithAnimation {} },
                    modifier = Modifier.align(Alignment.CenterEnd),
                )
            }

            SettingsCard {
                SettingsSwitchRow(
                    title = "Live stream",
                    description = "Continuously capture new log lines from this app",
                    checked = isLive,
                    onCheckedChange = onToggleLive,
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Follow latest",
                    description = "Auto-scroll to the bottom as new entries arrive",
                    checked = followTail,
                    onCheckedChange = onToggleFollow,
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Word wrap",
                    description = "Wrap long log lines inside the viewport",
                    checked = wordWrap,
                    onCheckedChange = onToggleWordWrap,
                )
            }

            SettingsCard {
                SettingsNavRow(
                    icon = Icons.Outlined.ContentCopy,
                    title = "Copy logs",
                    showChevron = false,
                    onClick = { dismissWithAnimation(onCopy) },
                )
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.Outlined.DeleteOutline,
                    title = "Clear logs",
                    iconTint = colors.error,
                    titleColor = colors.error,
                    showChevron = false,
                    onClick = { dismissWithAnimation(onClear) },
                )
            }
        }
    }
}
