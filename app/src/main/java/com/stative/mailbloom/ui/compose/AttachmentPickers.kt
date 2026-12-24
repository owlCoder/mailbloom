package com.stative.mailbloom.ui.compose

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.stative.mailbloom.data.repository.OutgoingAttachmentRef
import java.io.File

internal class AttachmentPickers(
    val takePhoto: () -> Unit,
    val pickImage: () -> Unit,
    val pickFile: () -> Unit,
)

@Composable
internal fun rememberAttachmentPickers(onPicked: (List<OutgoingAttachmentRef>) -> Unit): AttachmentPickers {
    val context = LocalContext.current

    val documents = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        onPicked(uris.map { context.attachmentFor(it) })
    }

    // The camera writes into the app's own cache through the FileProvider, so neither a
    // camera nor a storage permission is needed.
    var pendingPhoto by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val uri = pendingPhoto
        if (saved && uri != null) {
            val name = Uri.parse(uri).lastPathSegment ?: "photo.jpg"
            onPicked(listOf(OutgoingAttachmentRef(uri, name)))
        }
        pendingPhoto = null
    }

    return remember(documents, camera) {
        AttachmentPickers(
            takePhoto = {
                // Fails on devices without a camera app.
                runCatching {
                    val folder = File(context.cacheDir, "attachments/camera").apply { mkdirs() }
                    val file = File(folder, "IMG_${System.currentTimeMillis()}.jpg")
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    pendingPhoto = uri.toString()
                    camera.launch(uri)
                }
            },
            pickImage = { documents.launch(arrayOf("image/*")) },
            pickFile = { documents.launch(arrayOf("*/*")) },
        )
    }
}

private fun Context.attachmentFor(uri: Uri): OutgoingAttachmentRef {
    // Not every provider offers a lasting grant; the temporary one is enough to send now.
    runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    val name = runCatching {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()
    return OutgoingAttachmentRef(uri.toString(), name ?: uri.lastPathSegment ?: "attachment")
}
