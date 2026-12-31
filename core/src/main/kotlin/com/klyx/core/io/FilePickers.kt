package com.klyx.core.io

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.lang.ref.WeakReference
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume

object FilePickers {

    @Volatile
    private var activityRef: WeakReference<ComponentActivity>? = null

    private val nextKey = AtomicInteger(0)

    fun init(activity: ComponentActivity) {
        activityRef = WeakReference(activity)
    }

    private fun requireActivity(): ComponentActivity =
        activityRef?.get()?.takeUnless { it.isDestroyed }
            ?: error("FilePickers.init(activity) must be called with an active Activity before opening a picker.")

    suspend fun openDirectoryPicker(initialDirectory: FileRef? = null): FileRef? {
        val initialUri = (initialDirectory as? FileRef.Saf)?.uri
        return launchPicker(
            keyPrefix = "klyx_dir_picker_",
            contract = OpenDocumentTreeContract(),
            input = initialUri,
        )
    }

    suspend fun openFilePicker(mimeTypes: Array<String> = arrayOf("*/*")): FileRef? =
        launchPicker(
            keyPrefix = "klyx_file_picker_",
            contract = ActivityResultContracts.OpenDocument(),
            input = mimeTypes,
        )

    private suspend fun <I> launchPicker(
        keyPrefix: String,
        contract: ActivityResultContract<I, Uri?>,
        input: I,
    ): FileRef? = withContext(Dispatchers.Main.immediate) {
        val activity = requireActivity()
        val key = keyPrefix + nextKey.getAndIncrement()

        suspendCancellableCoroutine { cont ->
            val finished = AtomicBoolean(false)
            var launcher: ActivityResultLauncher<I>? = null
            var lifecycleObserver: DefaultLifecycleObserver? = null

            fun cleanup() {
                lifecycleObserver?.let { activity.lifecycle.removeObserver(it) }
                launcher?.unregister()
            }

            lifecycleObserver = object : DefaultLifecycleObserver {
                override fun onDestroy(owner: LifecycleOwner) {
                    if (finished.compareAndSet(false, true)) {
                        cleanup()
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }

            activity.lifecycle.addObserver(lifecycleObserver)
            launcher = activity.activityResultRegistry.register(key, contract) { uri ->
                if (finished.compareAndSet(false, true)) {
                    cleanup()
                    if (cont.isActive) cont.resume(uri?.let(FileRef::invoke))
                }
            }

            cont.invokeOnCancellation {
                if (finished.compareAndSet(false, true)) {
                    // unregister safely on the main thread even if cancelled from a background dispatcher
                    activity.runOnUiThread { cleanup() }
                }
            }

            launcher.launch(input)
        }
    }

    private class OpenDocumentTreeContract : ActivityResultContracts.OpenDocumentTree() {
        override fun createIntent(context: Context, input: Uri?): Intent =
            super.createIntent(context, input).apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && input != null) {
                    putExtra(DocumentsContract.EXTRA_INITIAL_URI, input)
                }
            }
    }
}
