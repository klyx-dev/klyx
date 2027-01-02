package com.klyx.v2.settings

import android.os.Process
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.itsvks.haumea.style.LineStyler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import java.io.IOException

internal enum class LogLevelFilter(val label: String, val minPriority: Int) {
    All("All", 0),
    Debug("D", 1),
    Info("I", 2),
    Warn("W", 3),
    Error("E", 4),
}

internal data class LogcatLine(
    val raw: String,
    val level: Char,
)

private val TimeFormatRegex = Regex(
    """^(\d{2}-\d{2}\s+\d{2}:\d{2}:\d{2}\.\d{3})\s+([VDIWEFA])/([^:(]+?)(?:\(\s*\d+\))?:\s?(.*)$""",
)

private val ThreadTimeFormatRegex = Regex(
    """^(\d{2}-\d{2}\s+\d{2}:\d{2}:\d{2}\.\d{3})\s+\d+\s+\d+\s+([VDIWEFA])\s+(\S+?)\s*:\s?(.*)$""",
)

internal fun levelPriority(level: Char): Int = when (level.uppercaseChar()) {
    'V' -> 0
    'D' -> 1
    'I' -> 2
    'W' -> 3
    'E', 'F', 'A' -> 4
    else -> 1
}

internal fun parseLogcatLine(raw: String, fallbackLevel: Char = 'I'): LogcatLine {
    TimeFormatRegex.matchEntire(raw)?.let { match ->
        return LogcatLine(raw = raw, level = match.groupValues[2].first())
    }
    ThreadTimeFormatRegex.matchEntire(raw)?.let { match ->
        return LogcatLine(raw = raw, level = match.groupValues[2].first())
    }
    val trimmed = raw.trimStart()
    val level = when {
        trimmed.startsWith("FATAL EXCEPTION") -> 'E'
        trimmed.startsWith("Caused by:") -> 'E'
        else -> fallbackLevel
    }
    return LogcatLine(raw = raw, level = level)
}

internal fun LogcatLine.matches(filter: LogLevelFilter): Boolean =
    levelPriority(level) >= filter.minPriority

@Immutable
internal data class LogPalette(
    val timestamp: Color,
    val tag: Color,
    val text: Color,
    val verbose: Color,
    val debug: Color,
    val info: Color,
    val warn: Color,
    val error: Color,
    val stackTrace: Color,
) {
    fun colorForLevel(level: Char): Color = when (level.uppercaseChar()) {
        'V' -> verbose
        'D' -> debug
        'I' -> info
        'W' -> warn
        'E', 'F', 'A' -> error
        else -> text
    }
}

internal fun ColorScheme.toLogPalette(isDark: Boolean): LogPalette = if (isDark) {
    LogPalette(
        timestamp = onSurfaceVariant.copy(alpha = 0.65f),
        tag = primary,
        text = onSurface,
        verbose = onSurfaceVariant.copy(alpha = 0.72f),
        debug = Color(0xFF64B5F6),
        info = Color(0xFF81C784),
        warn = Color(0xFFFFB74D),
        error = error,
        stackTrace = onSurfaceVariant.copy(alpha = 0.85f),
    )
} else {
    LogPalette(
        timestamp = onSurfaceVariant.copy(alpha = 0.72f),
        tag = primary,
        text = onSurface,
        verbose = onSurfaceVariant.copy(alpha = 0.75f),
        debug = Color(0xFF1565C0),
        info = Color(0xFF2E7D32),
        warn = Color(0xFFEF6C00),
        error = error,
        stackTrace = onSurfaceVariant.copy(alpha = 0.85f),
    )
}

internal fun logcatLineStyler(palette: LogPalette): LineStyler = LineStyler { _, text ->
    if (text.isEmpty()) return@LineStyler AnnotatedString("")

    val timeMatch = TimeFormatRegex.matchEntire(text)
    if (timeMatch != null) {
        return@LineStyler buildStyledLogLine(
            text = text,
            timeRange = timeMatch.groups[1]!!.range,
            levelRange = timeMatch.groups[2]!!.range,
            tagRange = timeMatch.groups[3]!!.range,
            messageRange = timeMatch.groups[4]!!.range,
            level = timeMatch.groupValues[2].first(),
            palette = palette,
        )
    }

    val threadTimeMatch = ThreadTimeFormatRegex.matchEntire(text)
    if (threadTimeMatch != null) {
        return@LineStyler buildStyledLogLine(
            text = text,
            timeRange = threadTimeMatch.groups[1]!!.range,
            levelRange = threadTimeMatch.groups[2]!!.range,
            tagRange = threadTimeMatch.groups[3]!!.range,
            messageRange = threadTimeMatch.groups[4]!!.range,
            level = threadTimeMatch.groupValues[2].first(),
            palette = palette,
        )
    }

    val trimmed = text.trimStart()
    val lineColor = when {
        trimmed.startsWith("FATAL EXCEPTION") || trimmed.startsWith("Caused by:") -> palette.error
        trimmed.startsWith("at ") -> palette.stackTrace
        else -> palette.text
    }
    buildAnnotatedString {
        append(text)
        addStyle(SpanStyle(color = lineColor), 0, text.length)
    }
}

private fun buildStyledLogLine(
    text: String,
    timeRange: IntRange,
    levelRange: IntRange,
    tagRange: IntRange,
    messageRange: IntRange,
    level: Char,
    palette: LogPalette,
): AnnotatedString {
    val levelColor = palette.colorForLevel(level)
    val messageColor = when (level.uppercaseChar()) {
        'E', 'F', 'A' -> palette.error
        'W' -> palette.warn
        'V' -> palette.verbose
        else -> palette.text
    }

    return buildAnnotatedString {
        append(text)
        addStyle(SpanStyle(color = palette.timestamp), timeRange.first, timeRange.last + 1)
        addStyle(
            SpanStyle(color = levelColor, fontWeight = FontWeight.Bold),
            levelRange.first,
            levelRange.last + 1,
        )
        addStyle(SpanStyle(color = palette.tag), tagRange.first, tagRange.last + 1)
        if (!messageRange.isEmpty()) {
            addStyle(
                SpanStyle(color = messageColor),
                messageRange.first,
                messageRange.last + 1,
            )
        }
    }
}

internal fun streamProcessLogcat(initialLines: Int = 500): Flow<String> = flow {
    val pid = Process.myPid()
    val process = try {
        ProcessBuilder(
            "logcat",
            "-v",
            "time",
            "-T",
            initialLines.toString(),
            "--pid=$pid",
        ).redirectErrorStream(true).start()
    } catch (_: IOException) {
        return@flow
    } catch (_: SecurityException) {
        return@flow
    }

    try {
        process.inputStream.bufferedReader().use { reader ->
            while (currentCoroutineContext().isActive) {
                val line = reader.readLine() ?: break
                emit(line)
            }
        }
    } finally {
        process.destroy()
    }
}.flowOn(Dispatchers.IO)
