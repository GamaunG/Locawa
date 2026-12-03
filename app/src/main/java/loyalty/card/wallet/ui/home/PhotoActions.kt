package loyalty.card.wallet.ui.home

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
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

private fun Context.copyToCache(uri: android.net.Uri): File? {
    val target = File(cacheDir, "picked-${System.currentTimeMillis()}.img")
    return runCatching {
        contentResolver.openInputStream(uri)?.use { input -> target.outputStream().use { input.copyTo(it) } }
        if (target.length() > 0) target else null
    }.getOrElse {
        target.delete()
        null
    }
}

@Composable
fun rememberPhotoActions(onReady: (File) -> Unit): PhotoActions {
    val context = LocalContext.current
    val currentOnReady by rememberUpdatedState(onReady)
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    val camera =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
            val file = pendingCameraFile
            pendingCameraFile = null
            if (ok && file != null && file.length() > 0) currentOnReady(file) else file?.delete()
        }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            val file = uri?.let { context.copyToCache(it) }
            if (file != null) currentOnReady(file)
        }
    return remember(context) {
        PhotoActions(
            takePhoto = {
                val (file, uri) = context.cameraOutputFile()
                pendingCameraFile = file
                runCatching { camera.launch(uri) }.onFailure { file.delete() }
            },
            pickFile = { runCatching { picker.launch(arrayOf("image/*")) } },
        )
    }
}
