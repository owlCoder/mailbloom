package com.stative.mailbloom.ui.settings

import androidx.annotation.RawRes
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.stative.mailbloom.R
import com.stative.mailbloom.ui.components.AppBar
import com.stative.mailbloom.ui.components.ListGroup
import com.stative.mailbloom.ui.components.ListRow
import com.stative.mailbloom.ui.components.MailScreen
import com.stative.mailbloom.ui.components.MailSheet
import com.stative.mailbloom.ui.components.groupPosition
import com.stative.mailbloom.ui.i18n.LocalStrings
import com.stative.mailbloom.ui.theme.MailTheme
import com.stative.mailbloom.ui.theme.MailType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class Library(val name: String, val license: String, @RawRes val text: Int? = null)

private val libraries = listOf(
    Library("AndroidX, Jetpack Compose, Material 3", "Apache License 2.0", R.raw.license_apache),
    Library("Kotlin, kotlinx.coroutines, kotlinx.serialization", "Apache License 2.0", R.raw.license_apache),
    Library("Dagger / Hilt", "Apache License 2.0", R.raw.license_apache),
    Library("JavaMail for Android", "EPL 2.0 / GPL 2.0 + Classpath Exception"),
    Library("Inter", "SIL Open Font License 1.1", R.raw.license_inter),
)

@Composable
fun LicensesScreen(onBack: () -> Unit) {
    val strings = LocalStrings.current
    var open by rememberSaveable { mutableStateOf<Int?>(null) }

    MailScreen(header = { AppBar(strings.openSourceLicenses, onBack = onBack) }) {
        ListGroup {
            libraries.forEachIndexed { index, library ->
                ListRow(
                    library.name,
                    subtitle = library.license,
                    position = groupPosition(index, libraries.size),
                    onClick = library.text?.let { { open = index } },
                )
            }
        }
    }

    val library = open?.let { libraries[it] } ?: return
    val resource = library.text ?: return
    val context = LocalContext.current
    val text by produceState("", resource) {
        value = withContext(Dispatchers.IO) {
            context.resources.openRawResource(resource).bufferedReader().use { it.readText() }
        }
    }
    MailSheet(onDismiss = { open = null }) {
        Text(library.name, style = MailType.screenTitle, color = MailTheme.colors.tx)
        Text(text, style = MailType.helper, color = MailTheme.colors.mu)
    }
}
