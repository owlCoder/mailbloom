package com.stative.mailbloom.ui.account

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.stative.mailbloom.discovery.ProviderId
import com.stative.mailbloom.ui.theme.appStyle

/** Letter badge and help page of each provider. Letters, not the trademarked logos. */
internal enum class ProviderBrand(val id: ProviderId, val letter: String, val color: Color, val helpUrl: String?) {
    GMAIL(ProviderId.GMAIL, "G", Color(0xFFC5372C), "https://myaccount.google.com/apppasswords"),
    OUTLOOK(ProviderId.OUTLOOK, "O", Color(0xFF0B62C4), "https://account.live.com"),
    INFOMANIAK(ProviderId.INFOMANIAK, "i", Color(0xFF0A5FD6), "https://manager.infomaniak.com"),
    OVH_ZIMBRA(ProviderId.OVH_ZIMBRA, "O", Color(0xFF123F6D), "https://www.ovh.com/manager"),
    OVH_MXPLAN(ProviderId.OVH_MXPLAN, "M", Color(0xFF1F4E8C), "https://www.ovh.com/manager"),
    ZIMBRA(ProviderId.ZIMBRA, "Z", Color(0xFF8A3B12), null),
    YAHOO(ProviderId.YAHOO, "Y", Color(0xFF5B1FA8), "https://login.yahoo.com/account/security"),
    ICLOUD(ProviderId.ICLOUD, "iC", Color(0xFF333A40), "https://account.apple.com"),
    ZOHO(ProviderId.ZOHO, "Z", Color(0xFF9C6A00), "https://accounts.zoho.com"),
    FASTMAIL(ProviderId.FASTMAIL, "F", Color(0xFF1D6F5F), "https://app.fastmail.com/settings/security"),
    OTHER(ProviderId.OTHER, "@", Color(0xFF4A4C50), null),
    ;

    companion object {
        fun of(id: ProviderId): ProviderBrand = entries.first { it.id == id }
    }
}

@Composable
internal fun ProviderBadge(brand: ProviderBrand, modifier: Modifier = Modifier) {
    Box(
        modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(brand.color),
        contentAlignment = Alignment.Center,
    ) {
        Text(brand.letter, style = appStyle(16f, FontWeight.Bold), color = Color.White)
    }
}

internal fun Context.openWebPage(url: String) {
    runCatching {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE))
    }
}
