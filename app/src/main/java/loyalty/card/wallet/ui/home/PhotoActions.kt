package loyalty.card.wallet.ui.home

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import loyalty.card.wallet.AppContainer
import java.io.File

/** Camera and document picker entry points; both hand a cached copy of the image to the caller. */
class PhotoActions(
    val takePhoto: () -> Unit,
    val pickFile: () -> Unit,
)

private fun Context.cameraOutputFile(): Pair<File, android.net.Uri> {
    val dir = File(cacheDir, "camera").apply { mkdirs() }
    val file = File(dir, "capture-${System.currentTimeMillis()}.jpg")
    return file to FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
}

/** Copies the picked document into the cache; returns null (and removes the copy) when nothing was read. */
private fun Context.copyToCache(uri: android.net.Uri): File? {
    val target = File(cacheDir, "picked-${System.currentTimeMillis()}.img")
    val copied =
        runCatching {
            contentResolver.openInputStream(uri)?.use { input -> target.outputStream().use { input.copyTo(it) } }
            target.length() > 0
        }.getOrDefault(false)
    if (copied) return target
    target.delete()
    return null
}

@Composable
fun rememberPhotoActions(onReady: (File) -> Unit): PhotoActions {
    val context = LocalContext.current
    val currentOnReady by rememberUpdatedState(onReady)
    // Kept as a path so the file survives process death while the camera app is in front.
    var pendingCameraPath by rememberSaveable { mutableStateOf<String?>(null) }
    val camera =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
            val file = pendingCameraPath?.let(::File)
            pendingCameraPath = null
            if (ok && file != null && file.length() > 0) currentOnReady(file) else file?.delete()
        }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            // Cloud providers can be slow; the copy must not block the main thread.
            val scope = AppContainer.from(context).applicationScope
            scope.launch(Dispatchers.IO) {
                val file = context.copyToCache(uri)
                if (file != null) withContext(Dispatchers.Main) { currentOnReady(file) }
            }
        }
    return remember(context) {
        PhotoActions(
            takePhoto = {
                val (file, uri) = context.cameraOutputFile()
                pendingCameraPath = file.absolutePath
                runCatching { camera.launch(uri) }.onFailure {
                    pendingCameraPath = null
                    file.delete()
                }
            },
            pickFile = { runCatching { picker.launch(arrayOf("image/*")) } },
        )
    }
}
