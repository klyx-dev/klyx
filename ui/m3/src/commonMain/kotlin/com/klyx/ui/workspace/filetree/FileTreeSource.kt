package com.klyx.ui.workspace.filetree

import androidx.compose.runtime.Immutable
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.io.files.Path

@Immutable
data class FileTreeEntry(
    val path: Path,
    val isDirectory: Boolean,
    val name: String = path.name,
    val file: PlatformFile = PlatformFile(path),
) {
    internal val sortKey = name.lowercase()
}

@Immutable
data class FileTreeCapabilities(
    val createFile: Boolean = false,
    val createDirectory: Boolean = false,
    val rename: Boolean = false,
    val delete: Boolean = false,
    val move: Boolean = false,
) {
    companion object {
        val None = FileTreeCapabilities()

        val All = FileTreeCapabilities(
            createFile = true,
            createDirectory = true,
            rename = true,
            delete = true,
            move = true
        )
    }
}

interface FileTreeSource {

    val root: Path

    val rootName: String get() = root.name
    val rootEntry: FileTreeEntry get() = FileTreeEntry(root, isDirectory = true, name = rootName)
    val capabilities: FileTreeCapabilities get() = FileTreeCapabilities.None

    fun capabilitiesFor(path: Path): FileTreeCapabilities = capabilities

    // emit the id of any directory whose contents changed. only loaded dirs are refreshed.
    val changes: Flow<Path> get() = emptyFlow()

    suspend fun list(directory: Path): List<FileTreeEntry>

    // all mutations return the NEW path of the created / renamed / moved entry
    suspend fun createFile(parent: Path, name: String): Path = unsupported()
    suspend fun createDirectory(parent: Path, name: String): Path = unsupported()
    suspend fun rename(path: Path, newName: String): Path = unsupported()
    suspend fun move(path: Path, targetDirectory: Path): Path = unsupported()
    suspend fun delete(path: Path): Unit = unsupported()
}

private fun unsupported(): Nothing = throw UnsupportedOperationException("Not supported by this FileTreeSource")

internal val EntryComparator = Comparator<FileTreeEntry> { a, b ->
    when {
        a.isDirectory != b.isDirectory -> if (a.isDirectory) -1 else 1
        else -> {
            val c = naturalCompare(a.sortKey, b.sortKey)
            if (c != 0) c else a.name.compareTo(b.name)
        }
    }
}

internal fun naturalCompare(a: String, b: String): Int {
    var i = 0
    var j = 0
    var tie = 0 // differing leading zeros only matter as a last tie-breaker
    while (i < a.length && j < b.length) {
        val ca = a[i]
        val cb = b[j]
        if (ca in '0'..'9' && cb in '0'..'9') {
            var si = i
            while (si < a.length && a[si] == '0') si++
            var sj = j
            while (sj < b.length && b[sj] == '0') sj++
            var ei = si
            while (ei < a.length && a[ei] in '0'..'9') ei++
            var ej = sj
            while (ej < b.length && b[ej] in '0'..'9') ej++
            val la = ei - si
            val lb = ej - sj
            if (la != lb) return la - lb
            for (k in 0 until la) {
                val d = a[si + k] - b[sj + k]
                if (d != 0) return d
            }
            if (tie == 0) tie = (si - i) - (sj - j)
            i = ei
            j = ej
        } else {
            if (ca != cb) return ca.compareTo(cb)
            i++
            j++
        }
    }
    val rest = (a.length - i) - (b.length - j)
    return if (rest != 0) rest else tie
}
