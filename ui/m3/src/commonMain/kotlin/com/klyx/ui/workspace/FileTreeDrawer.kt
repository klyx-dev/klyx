package com.klyx.ui.workspace

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.DrawerState
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import com.klyx.runtime.workspace.ProjectId
import com.klyx.runtime.workspace.Workspace
import com.klyx.ui.workspace.filetree.FileTree
import com.klyx.ui.workspace.filetree.FileTreeCapabilities
import com.klyx.ui.workspace.filetree.FileTreeEntry
import com.klyx.ui.workspace.filetree.FileTreeSource
import com.klyx.ui.workspace.filetree.FileTreeState
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.delete
import io.github.vinceglb.filekit.isDirectory
import io.github.vinceglb.filekit.list
import io.github.vinceglb.filekit.toKotlinxIoPath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import org.koin.compose.koinInject

@Composable
fun FileTreeDrawer(
    drawerState: DrawerState,
    onOpenFile: (PlatformFile) -> Unit,
    modifier: Modifier = Modifier,
    screenContent: @Composable () -> Unit
) {
    val workspace: Workspace = koinInject()

    val activeProjectId by workspace.activeProjectId.collectAsStateWithLifecycle()
    val allProjects by workspace.projects.collectAsStateWithLifecycle()

    val scope = rememberCoroutineScope()
    val scrollStates = rememberSaveableStateHolder()
    val treeStates = remember { mutableStateMapOf<ProjectId, FileTreeState>() }
    LaunchedEffect(allProjects) {
        for (id in treeStates.keys - allProjects.keys) {
            treeStates.remove(id)
            scrollStates.removeState(id.value)
        }
    }

    ModalNavigationDrawer(
        modifier = modifier,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier
                    .fillMaxWidth(0.7f)
                    .imePadding(),
                drawerState = drawerState
            ) {
                (val id, val root) = allProjects[activeProjectId] ?: return@ModalDrawerSheet
                val state = treeStates.getOrPut(id) {
                    FileTreeState(PlatformFileSource(root), scope, showRoot = false)
                }
                scrollStates.SaveableStateProvider(id.value) {
                    FileTree(
                        state = state,
                        onFileClick = { entry ->
                            onOpenFile(entry.file)
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        gesturesEnabled = drawerState.isOpen,
        drawerState = drawerState,
        content = screenContent
    )
}

class PlatformFileSource(root: PlatformFile) : FileTreeSource by platformTreeSource(root)

internal expect fun platformTreeSource(root: PlatformFile): FileTreeSource

internal class LocalFileTreeSource(root: PlatformFile) : FileTreeSource {
    override val root = root.toKotlinxIoPath()

    override val capabilities = FileTreeCapabilities.All

    private val mutationLock = Mutex()

    override suspend fun createFile(parent: Path, name: String): Path = mutate {
        child(parent, name).also { createEmptyFile(it) }
    }

    override suspend fun createDirectory(parent: Path, name: String): Path = mutate {
        child(parent, name).also { SystemFileSystem.createDirectories(it, mustCreate = true) }
    }

    override suspend fun rename(path: Path, newName: String): Path = mutate {
        val parent = requireNotNull(path.parent) { "Cannot rename the filesystem root." }
        relocate(path, child(parent, newName))
    }

    override suspend fun move(path: Path, targetDirectory: Path): Path = mutate {
        relocate(path, Path(targetDirectory, path.name))
    }

    override suspend fun delete(path: Path) = mutate {
        require(path != root) { "Cannot delete the workspace root." }
        PlatformFile(path).delete(mustExist = true, recursively = true)
    }

    private fun child(parent: Path, name: String): Path {
        require(name.isNotBlank() && name != "." && name != ".." && '/' !in name && '\\' !in name && '\u0000' !in name) {
            "Enter a single file or folder name."
        }
        check(SystemFileSystem.metadataOrNull(parent)?.isDirectory == true) {
            "Parent folder no longer exists."
        }
        return Path(parent, name)
    }

    private fun relocate(path: Path, destination: Path): Path {
        require(path != root) { "Cannot move the workspace root." }
        if (path == destination) return path
        check(!SystemFileSystem.exists(destination)) { "An entry named ${destination.name} already exists." }
        SystemFileSystem.atomicMove(path, destination)
        return destination
    }

    private suspend fun <T> mutate(action: suspend () -> T): T =
        withContext(Dispatchers.IO) { mutationLock.withLock { action() } }

    override suspend fun list(directory: Path): List<FileTreeEntry> {
        return withContext(Dispatchers.IO) {
            val file = PlatformFile(directory)
            file.list().map { FileTreeEntry(it.toKotlinxIoPath(), it.isDirectory()) }
        }
    }
}

internal expect fun createEmptyFile(path: Path)
