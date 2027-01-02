package com.klyx.v2.crash

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Process
import android.widget.Toast
import androidx.annotation.RequiresApi
import com.klyx.BuildInfo
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.system.exitProcess

@Serializable
data class CrashReport(
    val id: String = "",
    val timestamp: String,
    val createdAtMs: Long = 0L,
    val kind: String,
    val versionName: String,
    val versionCode: Long,
    val commit: String,
    val branch: String,
    val device: String,
    val android: String,
    val thread: String,
    val exceptionClass: String,
    val message: String,
    val stackTrace: String,
    val logTail: String,
)

fun CrashReport.kindLabel(): String = when (kind) {
    "native_crash" -> "Native crash"
    "anr" -> "ANR"
    "low_memory" -> "Low memory"
    else -> "Crash"
}

fun CrashReport.toShareText(): String = buildString {
    appendLine("Klyx crash report")
    appendLine("Time: $timestamp")
    appendLine("Kind: ${kindLabel()}")
    appendLine("Version: $versionName ($versionCode)")
    appendLine("Commit: $commit ($branch)")
    appendLine("Device: $device")
    appendLine("Android: $android")
    appendLine("Thread: $thread")
    appendLine("Exception: $exceptionClass")
    appendLine("Message: $message")
    appendLine()
    appendLine("Stack trace:")
    appendLine(stackTrace)
    if (logTail.isNotBlank()) {
        appendLine()
        appendLine("Recent logs:")
        appendLine(logTail)
    }
}

object CrashReporter {
    private const val DIR = "crashes"
    private const val HISTORY_DIR = "history"
    private const val PENDING_FILE = "pending.json"
    private const val MAX_HISTORY = 20

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()

        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                save(app, reportForJvmCrash(app, thread, throwable))
            } catch (_: Throwable) {
                // ignore
            }

            previous?.uncaughtException(thread, throwable) ?: run {
                Process.killProcess(Process.myPid())
                exitProcess(10)
            }
        }
    }

    fun capturePreviousExit(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return

        val app = context.applicationContext
        if (pendingFile(app).exists()) return

        try {
            val manager = app.getSystemService(ActivityManager::class.java) ?: return
            val reasons = manager.getHistoricalProcessExitReasons(app.packageName, 0, 5)

            for (info in reasons) {
                val kind = when (info.reason) {
                    ApplicationExitInfo.REASON_ANR -> "anr"
                    ApplicationExitInfo.REASON_CRASH_NATIVE -> "native_crash"
                    ApplicationExitInfo.REASON_CRASH -> "crash"
                    ApplicationExitInfo.REASON_LOW_MEMORY -> "low_memory"
                    else -> continue
                }

                val trace = readTrace(info)
                if (kind == "crash" && trace.isBlank()) return

                val reportId = "${info.timestamp}_$kind"
                if (historyFile(app, reportId).exists()) return

                val report = baseReport(app).copy(
                    id = reportId,
                    timestamp = formatTime(info.timestamp),
                    createdAtMs = info.timestamp,
                    kind = kind,
                    thread = "system",
                    exceptionClass = "ApplicationExitInfo",
                    message = buildString {
                        append("reason=")
                        append(info.reason)
                        val description = info.description
                        if (!description.isNullOrBlank()) {
                            append(" (")
                            append(description)
                            append(')')
                        }
                    },
                    stackTrace = trace.ifBlank { "(no trace)" },
                )

                save(app, report)
                break
            }
        } catch (_: Throwable) {
            // ignore
        }
    }

    fun loadPending(context: Context): CrashReport? {
        val file = pendingFile(context)
        if (!file.exists()) return null

        return try {
            val decoded = json.decodeFromString(CrashReport.serializer(), file.readText())
            ensureHistoryCopy(context, decoded)
            decoded
        } catch (_: Throwable) {
            file.delete()
            null
        }
    }

    fun clearPending(context: Context) {
        pendingFile(context).delete()
    }

    fun listHistory(context: Context): List<CrashReport> {
        val dir = historyDir(context)
        if (!dir.exists()) return emptyList()
        return dir.listFiles { f -> f.isFile && f.extension == "json" }
            .orEmpty()
            .mapNotNull { file ->
                try {
                    json.decodeFromString(CrashReport.serializer(), file.readText())
                } catch (_: Throwable) {
                    file.delete()
                    null
                }
            }
            .sortedByDescending { it.createdAtMs }
    }

    fun deleteReport(context: Context, id: String) {
        if (id.isBlank()) return
        historyFile(context, id).delete()
    }

    fun clearHistory(context: Context) {
        val dir = historyDir(context)
        if (dir.exists()) {
            dir.listFiles().orEmpty().forEach { it.delete() }
        }
        clearPending(context)
    }

    fun copyReport(context: Context, report: CrashReport) {
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText("Klyx crash report", report.toShareText()))
        Toast.makeText(context, "Crash report copied", Toast.LENGTH_SHORT).show()
    }

    fun shareReport(context: Context, report: CrashReport) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Klyx crash report")
            putExtra(Intent.EXTRA_TEXT, report.toShareText())
        }
        val chooser = Intent.createChooser(intent, "Share crash report")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    fun openGitHubIssue(context: Context, report: CrashReport) {
        val title = "Crash: ${report.exceptionClass}"
        val body = report.toShareText().take(6000)
        val url = "https://github.com/klyx-dev/klyx/issues/new" +
                "?title=${Uri.encode(title)}" +
                "&body=${Uri.encode(body)}" +
                "&labels=crash,alpha"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    private fun reportForJvmCrash(
        context: Context,
        thread: Thread,
        throwable: Throwable,
    ): CrashReport {
        val now = System.currentTimeMillis()
        return baseReport(context).copy(
            id = "${now}_crash",
            timestamp = formatTime(now),
            createdAtMs = now,
            kind = "crash",
            thread = thread.name,
            exceptionClass = throwable.javaClass.name,
            message = throwable.message ?: "(no message)",
            stackTrace = throwable.stackTraceToString(),
        )
    }

    private fun baseReport(context: Context): CrashReport {
        val now = System.currentTimeMillis()
        val info = context.packageManager.getPackageInfo(context.packageName, 0)

        return CrashReport(
            id = "${now}_crash",
            timestamp = formatTime(now),
            createdAtMs = now,
            kind = "crash",
            versionName = info?.versionName ?: "?",
            versionCode = info?.longVersionCode ?: 0L,
            commit = BuildInfo.COMMIT,
            branch = BuildInfo.BRANCH,
            device = "${Build.MANUFACTURER} ${Build.MODEL}",
            android = "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})",
            thread = "main",
            exceptionClass = "",
            message = "",
            stackTrace = "",
            logTail = redact(readRecentLogcat()),
        )
    }

    private fun readRecentLogcat(): String = try {
        val process = ProcessBuilder("logcat", "-d", "-t", "200").start()
        try {
            process.inputStream.bufferedReader().use { it.readText() }
        } finally {
            process.destroy()
        }
    } catch (_: IOException) {
        ""
    } catch (_: SecurityException) {
        ""
    }

    private fun save(context: Context, report: CrashReport) {
        val dir = crashesDir(context).apply { val _ = mkdirs() }
        val encoded = json.encodeToString(CrashReport.serializer(), report)
        File(dir, PENDING_FILE).writeText(encoded)
        writeHistoryEntry(context, report, encoded)
    }

    private fun ensureHistoryCopy(context: Context, report: CrashReport) {
        val safeId =
            report.id.ifBlank { "pending_${report.createdAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()}" }
        val file = historyFile(context, safeId)
        if (!file.exists()) {
            val normalized = if (report.id.isBlank()) report.copy(id = safeId) else report
            writeHistoryEntry(context, normalized, json.encodeToString(CrashReport.serializer(), normalized))
        }
    }

    private fun writeHistoryEntry(context: Context, report: CrashReport, encoded: String) {
        val dir = historyDir(context).apply { val _ = mkdirs() }
        val id = report.id.ifBlank { "${System.currentTimeMillis()}_${report.kind}" }
        historyFile(context, id).writeText(encoded)
        pruneHistory(dir)
    }

    private fun pruneHistory(dir: File) {
        val files = dir.listFiles { f -> f.isFile && f.extension == "json" }.orEmpty()
        if (files.size <= MAX_HISTORY) return
        files.sortedByDescending { it.lastModified() }
            .drop(MAX_HISTORY)
            .forEach { val _ = it.delete() }
    }

    private fun crashesDir(context: Context): File = File(context.filesDir, DIR)

    private fun historyDir(context: Context): File = File(crashesDir(context), HISTORY_DIR)

    private fun pendingFile(context: Context): File = File(crashesDir(context), PENDING_FILE)

    private fun historyFile(context: Context, id: String): File {
        val sanitized = id.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(historyDir(context), "$sanitized.json")
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun readTrace(info: ApplicationExitInfo) = try {
        info.traceInputStream?.use { input ->
            if (info.reason == ApplicationExitInfo.REASON_CRASH_NATIVE) {
                NativeCrashTrace.read(input)
            } else {
                val buffer = ByteArray(64 * 1024)
                val read = input.read(buffer)
                if (read > 0) String(buffer, 0, read) else ""
            }
        } ?: ""
    } catch (_: Throwable) {
        ""
    }

    private fun formatTime(millis: Long): String =
        SimpleDateFormat("dd-MM-yyyy HH:mm:ss", Locale.ENGLISH).format(Date(millis))

    @SuppressLint("SdCardPath")
    private fun redact(value: String): String = value
        .replace(Regex("/storage/emulated/\\d+"), "<storage>")
        .replace(Regex("/sdcard"), "<storage>")
        .replace(Regex("/data/user/\\d+/[^/\\s]+"), "<app-data>")
}
