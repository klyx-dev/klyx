package com.klyx.ui.workspace.filetree

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.io.files.Path

/**
 * A visible row.
 *
 * With compact folders a row can represent a chain `a/b/c`: [entry] is the deepest folder (`c`),
 * [label] is `a/b/c` and [chain] holds the paths head..tail.
 */
@Immutable
data class FileTreeRow(
    val entry: FileTreeEntry,
    val label: String,
    val depth: Int,
    val expanded: Boolean,
    val loading: Boolean,
    val failed: Boolean,
    /** direct parent directory of [entry]. */
    val parent: Path,
    /** entry path of the row above in the tree (null for top-level rows). */
    val visualParent: Path?,
    /** paths head..tail when this row is a compacted chain, empty otherwise. */
    val chain: List<Path>
) {
    val path = entry.path
    val isDirectory = entry.isDirectory
}

@Immutable
sealed interface FileTreeDialog {
    data class NewEntry(val parent: Path, val isDirectory: Boolean) : FileTreeDialog
    data class Rename(val row: FileTreeRow) : FileTreeDialog
    data class ConfirmDelete(val row: FileTreeRow) : FileTreeDialog
    data class Failure(val message: String) : FileTreeDialog
}

class FileTreeMenuItem(
    val label: String,
    val enabled: Boolean = true,
    val destructive: Boolean = false,
    val separatorBefore: Boolean = false,
    val onClick: () -> Unit,
)

private data class Model(
    val expanded: PersistentSet<Path> = persistentSetOf(),
    val children: PersistentMap<Path, List<FileTreeEntry>> = persistentMapOf(),
    val loading: PersistentSet<Path> = persistentSetOf(),
    val errors: PersistentMap<Path, Throwable> = persistentMapOf(),
)

@Stable
class FileTreeState(
    private val source: FileTreeSource,
    private val scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    val showRoot: Boolean = false,
    private val compact: Boolean = true,
    initiallyExpanded: Set<Path> = emptySet(),
) {
    val root get() = source.root
    val capabilities get() = source.capabilities

    private val model = MutableStateFlow(Model())
    private val jobs = HashMap<Path, Job>()
    private val dirty = HashSet<Path>()
    private val rootEntry by lazy { source.rootEntry }

    val rows: StateFlow<List<FileTreeRow>> = model
        .map(::flatten)
        .flowOn(dispatcher)
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    var selected: Path? by mutableStateOf(null)
        private set

    // set after create / rename / move: the UI scrolls to this path once its row exists.
    var revealPath: Path? by mutableStateOf(null)
        private set

    var dialog: FileTreeDialog? by mutableStateOf(null)
        private set

    init {
        expand(source.root)
        initiallyExpanded.forEach { expand(it) }
        scope.launch {
            source.changes.collect { dir ->
                if (dir in model.value.children) refresh(dir)
            }
        }
    }

    fun select(path: Path?) {
        selected = path
    }

    internal fun consumeReveal(path: Path) {
        if (revealPath == path) revealPath = null
    }

    fun isRoot(row: FileTreeRow) = row.path == source.root

    fun expand(path: Path) {
        model.update { it.copy(expanded = it.expanded.adding(path)) }
        ensureLoaded(path)
    }

    fun collapse(path: Path) {
        model.update { it.copy(expanded = it.expanded.removing(path)) }
    }

    // expands every segment of a compact chain
    fun expand(row: FileTreeRow) {
        if (!row.isDirectory) return
        val paths = row.chain.ifEmpty { listOf(row.path) }
        model.update { it.copy(expanded = it.expanded.addingAll(paths)) }
        ensureLoaded(row.path)
    }

    fun collapse(row: FileTreeRow) {
        val paths = row.chain.ifEmpty { listOf(row.path) }
        model.update { it.copy(expanded = it.expanded.removingAll(paths)) }
    }

    fun toggle(row: FileTreeRow) {
        if (!row.isDirectory) return
        if (row.expanded) collapse(row) else expand(row)
    }

    fun collapseAll() {
        model.update { it.copy(expanded = persistentSetOf(source.root)) }
    }

    fun refresh(path: Path) {
        if (path in jobs) {
            dirty += path // run again once the in-flight load finishes
        } else {
            startLoad(path, silent = path in model.value.children)
        }
    }

    var refreshing by mutableStateOf(false)
        private set

    fun refreshAll() {
        if (refreshing) return
        refreshing = true
        val directories = buildSet {
            addAll(model.value.children.keys)
            addAll(model.value.errors.keys)
            add(root)
        }
        directories.forEach(::refresh)
        scope.launch {
            try {
                for (directory in directories) {
                    while (true) {
                        val job = jobs[directory] ?: break
                        job.join()
                    }
                }
            } finally {
                refreshing = false
            }
        }
    }

    private fun ensureLoaded(path: Path) {
        if (path !in model.value.children && path !in jobs) startLoad(path, silent = false)
    }

    private fun startLoad(path: Path, silent: Boolean) {
        if (!silent) {
            model.update { it.copy(loading = it.loading.adding(path), errors = it.errors.removing(path)) }
        }

        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                val list = withContext(dispatcher) { source.list(path).sortedWith(EntryComparator) }
                model.update {
                    it.copy(
                        children = it.children.putting(path, list),
                        loading = it.loading.removing(path),
                        errors = it.errors.removing(path),
                    )
                }
                // preload the only child so compact chains (a/b/c) can form without a second click
                if (compact && list.size == 1 && list[0].isDirectory) {
                    val child = list[0].path
                    if (child !in model.value.children && child !in jobs) startLoad(child, silent = true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                model.update { it.copy(loading = it.loading.removing(path), errors = it.errors.putting(path, e)) }
            } finally {
                if (jobs[path] === coroutineContext[Job]) jobs.remove(path)
                if (dirty.remove(path)) startLoad(path, silent = true)
            }
        }
        jobs[path] = job
        job.start()
    }

    private fun flatten(model: Model): List<FileTreeRow> {
        val out = ArrayList<FileTreeRow>(256)

        fun visit(
            head: FileTreeEntry,
            depth: Int,
            parent: Path,
            visualParent: Path?,
            canCompact: Boolean,
        ) {
            var tail = head
            var tailParent = parent
            var label = head.name
            var chain: ArrayList<Path>? = null

            if (compact && canCompact && head.isDirectory) {
                while (true) {
                    val kids = model.children[tail.path] ?: break
                    if (kids.size != 1 || !kids[0].isDirectory) break
                    val next = kids[0]
                    if (chain == null) chain = arrayListOf(head.path)
                    chain.add(next.path)
                    tailParent = tail.path
                    tail = next
                    label = label + "/" + next.name
                }
            }

            val open = head.isDirectory && head.path in model.expanded
            out += FileTreeRow(
                entry = tail,
                label = label,
                depth = depth,
                expanded = open,
                loading = tail.path in model.loading,
                failed = tail.path in model.errors,
                parent = tailParent,
                visualParent = visualParent,
                chain = chain ?: emptyList()
            )

            if (open) {
                val tailPath = tail.path
                model.children[tailPath]?.forEach { visit(it, depth + 1, tailPath, tailPath, true) }
            }
        }

        if (showRoot) {
            visit(rootEntry, 0, Path("__root__"), null, canCompact = false)
        } else {
            model.children[source.root]?.forEach { visit(it, 0, source.root, null, canCompact = true) }
        }

        return out
    }

    fun canCreate(): Boolean = capabilities.createFile || capabilities.createDirectory
    fun canRename(row: FileTreeRow) = source.capabilitiesFor(row.path).rename && !isRoot(row)
    fun canDelete(row: FileTreeRow) = source.capabilitiesFor(row.path).delete && !isRoot(row)
    fun canDrag(row: FileTreeRow?) = row != null && source.capabilitiesFor(row.path).move && !isRoot(row)

    fun requestNewFile(parent: Path) {
        dialog = FileTreeDialog.NewEntry(parent, isDirectory = false)
    }

    fun requestNewFolder(parent: Path) {
        dialog = FileTreeDialog.NewEntry(parent, isDirectory = true)
    }

    fun requestRename(row: FileTreeRow) {
        if (canRename(row)) dialog = FileTreeDialog.Rename(row)
    }

    fun requestDelete(row: FileTreeRow) {
        if (canDelete(row)) dialog = FileTreeDialog.ConfirmDelete(row)
    }

    fun dismissDialog() {
        dialog = null
    }

    /**
     * Formats [path] relative to [root] using display names from loaded entries
     */
    fun displayLocation(path: Path): String {
        val rootLabel = source.rootName.ifBlank { root.name.ifBlank { "Root" } }
        if (path == root) return rootLabel

        val children = model.value.children
        val parts = ArrayDeque<String>()
        var current: Path? = path
        var guard = 0
        while (current != null && current != root && guard < 64) {
            val parent = current.parent
            val match = parent?.let { p -> children[p]?.firstOrNull { it.path == current } }
            val segment = match?.name?.ifBlank { current.name } ?: current.name
            if (segment.isNotEmpty()) parts.addFirst(segment)
            current = parent
            guard++
        }
        return if (parts.isEmpty()) rootLabel else "$rootLabel/${parts.joinToString("/")}"
    }

    /**
     * Returns an error message or null when [name] is acceptable inside [parent].
     */
    fun validateName(parent: Path, name: String, ignorePath: Path? = null): String? {
        val n = name.trim()
        return when {
            n.isEmpty() -> "Name can't be empty"
            n == "." || n == ".." -> "Invalid name"
            '/' in n || '\\' in n -> "Name can't contain / or \\"
            model.value.children[parent]?.any { it.name == n && it.path != ignorePath } == true -> "\"$n\" already exists"
            else -> null
        }
    }

    fun create(parent: Path, name: String, directory: Boolean) = mutate {
        val path = withContext(dispatcher) {
            if (directory) source.createDirectory(parent, name) else source.createFile(parent, name)
        }
        reloadAfterChange(parent)
        selected = path
        revealPath = path
    }

    fun rename(row: FileTreeRow, newName: String) = mutate {
        val newPath = withContext(dispatcher) { source.rename(row.path, newName) }
        purge(row.path)
        refresh(row.parent)
        if (row.isDirectory && row.expanded) expand(newPath)
        if (selected == row.path) selected = newPath
        revealPath = newPath
    }

    fun delete(row: FileTreeRow) = mutate {
        withContext(dispatcher) { source.delete(row.path) }
        purge(row.path)
        refresh(row.parent)
        if (selected == row.path) selected = row.visualParent
    }

    fun move(row: FileTreeRow, targetDirectory: Path) = mutate {
        val newPath = withContext(dispatcher) { source.move(row.path, targetDirectory) }
        purge(row.path)
        refresh(row.parent)
        reloadAfterChange(targetDirectory)
        if (row.isDirectory && row.expanded) expand(newPath)
        selected = newPath
        revealPath = newPath
    }

    fun reloadAfterChange(directory: Path) {
        val wasLoaded = directory in model.value.children
        expand(directory) // loads it when it was never loaded
        if (wasLoaded) refresh(directory)
    }

    // drops [root] and every cached descendant
    private fun purge(root: Path) {
        jobs.remove(root)?.cancel()
        model.update { m ->
            var expanded = m.expanded
            var children = m.children
            var loading = m.loading
            var errors = m.errors
            val stack = ArrayDeque<Path>()
            stack.add(root)
            while (stack.isNotEmpty()) {
                val path = stack.removeLast()
                children[path]?.forEach { if (it.isDirectory) stack.add(it.path) }
                expanded = expanded.removing(path)
                children = children.removing(path)
                loading = loading.removing(path)
                errors = errors.removing(path)
            }
            m.copy(expanded = expanded, children = children, loading = loading, errors = errors)
        }
    }

    private fun mutate(block: suspend () -> Unit) {
        scope.launch {
            try {
                block()
            } catch (e: Throwable) {
                if (e is CancellationException) ensureActive()
                dialog = FileTreeDialog.Failure(e.message ?: e.toString())
            }
        }
    }

    // [row] == null means the empty area below the rows (acts on the root)
    fun defaultMenu(row: FileTreeRow?) = buildList {
        val dir = when {
            row == null -> source.root
            row.isDirectory -> row.path
            else -> row.parent
        }

        val c = source.capabilitiesFor(dir)
        if (c.createFile) add(FileTreeMenuItem("New File...") { requestNewFile(dir) })
        if (c.createDirectory) add(FileTreeMenuItem("New Folder...") { requestNewFolder(dir) })
        if (row != null && row.isDirectory) {
            add(
                FileTreeMenuItem(
                    label = if (row.expanded) "Collapse" else "Expand",
                    separatorBefore = isNotEmpty(),
                    onClick = { toggle(row) }
                )
            )
        }
        add(FileTreeMenuItem("Refresh", separatorBefore = isNotEmpty()) { refresh(dir) })
        add(FileTreeMenuItem("Refresh All") { refreshAll() })
        add(FileTreeMenuItem("Collapse All") { collapseAll() })
        if (row != null) {
            if (canRename(row)) add(FileTreeMenuItem("Rename...", separatorBefore = true) { requestRename(row) })
            if (canDelete(row)) {
                add(
                    FileTreeMenuItem(
                        label = "Delete",
                        destructive = true,
                        separatorBefore = !canRename(row),
                        onClick = { requestDelete(row) }
                    )
                )
            }
        }
    }
}

@Composable
fun rememberFileTreeState(
    source: FileTreeSource,
    showRoot: Boolean = false,
    compact: Boolean = true,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
    initiallyExpanded: Set<Path> = emptySet(),
): FileTreeState {
    val scope = rememberCoroutineScope()
    return remember(source, showRoot, compact, dispatcher) {
        FileTreeState(
            source = source,
            scope = scope,
            dispatcher = dispatcher,
            showRoot = showRoot,
            compact = compact,
            initiallyExpanded = initiallyExpanded
        )
    }
}
