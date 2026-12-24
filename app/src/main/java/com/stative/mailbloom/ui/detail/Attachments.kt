package com.stative.mailbloom.ui.detail

import com.stative.mailbloom.ui.components.Spinner
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.stative.mailbloom.ui.components.GroupPosition
import com.stative.mailbloom.ui.components.IconAction
import com.stative.mailbloom.ui.components.ListRow
import com.stative.mailbloom.ui.components.MailIcons
import com.stative.mailbloom.ui.i18n.LocalStrings
import com.stative.mailbloom.ui.theme.MailTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One attachment: tap to open, arrow to save. Either downloads it first if needed. */
@Composable
internal fun AttachmentRow(
    attachment: AttachmentUi,
    position: GroupPosition,
    onDownload: (onReady: (uri: String) -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    val mimeType = attachment.mimeType.ifBlank { "*/*" }

    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(mimeType)) { destination ->
        val source = attachment.localUri
        if (destination == null || source == null) return@rememberLauncherForActivityResult
        scope.launch {
            // Off the main thread: attachments run to tens of megabytes.
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(Uri.parse(source))?.use { input ->
                        context.contentResolver.openOutputStream(destination)?.use { output -> input.copyTo(output) }
                    } != null
                }.getOrDefault(false)
            }
            toast(if (saved) strings.attachmentSaved else strings.downloadFailed)
        }
    }

    fun open(uri: String) {
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(Uri.parse(uri), mimeType)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            toast(strings.noAppForAttachment)
        }
    }

    ListRow(
        title = attachment.fileName,
        subtitle = formatSize(attachment.sizeBytes),
        icon = if (attachment.mimeType.startsWith("image/")) MailIcons.Image else MailIcons.File,
        position = position,
        onClick = { attachment.localUri?.let(::open) ?: onDownload(::open) },
    ) {
        if (attachment.isDownloading) {
            Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                Spinner()
            }
        } else {
            IconAction(
                icon = MailIcons.Download,
                label = strings.saveToDevice,
                onClick = {
                    if (attachment.localUri != null) saveLauncher.launch(attachment.fileName)
                    else onDownload { saveLauncher.launch(attachment.fileName) }
                },
            )
        }
    }
}

private fun formatSize(bytes: Long): String = when {
    bytes >= 1_048_576 -> "%.1f MB".format(bytes / 1_048_576.0)
    bytes >= 1_024 -> "%.0f KB".format(bytes / 1_024.0)
    else -> "$bytes B"
}
