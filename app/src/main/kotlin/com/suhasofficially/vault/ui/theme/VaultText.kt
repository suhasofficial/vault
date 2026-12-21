package com.suhasofficially.vault.ui.theme

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val ScreenTitle = TextStyle(
    fontFamily = FontFamily.Default,
    fontSize = 28.sp,
    fontWeight = FontWeight.Bold
)

val SectionTitle = TextStyle(
    fontFamily = FontFamily.Default,
    fontSize = 18.sp,
    fontWeight = FontWeight.SemiBold
)

val Overline = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontSize = 11.sp,
    letterSpacing = 1.2.sp,
    color = Color.White.copy(alpha = 0.60f),
    platformStyle = PlatformTextStyle(includeFontPadding = false)
)

val Body = TextStyle(
    fontFamily = FontFamily.Default,
    fontSize = 14.sp
)

val Caption = TextStyle(
    fontFamily = FontFamily.Default,
    fontSize = 12.sp
)

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun VaultTextPreview() {
    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(vaultText(VaultRes.string.ui_vault_screen), style = ScreenTitle, color = Color.White)
        Text(vaultText(VaultRes.string.ui_section_title_alt), style = SectionTitle, color = Color.White)
        Text(vaultText(VaultRes.string.ui_small_uppercase_label), style = Overline)
        Text(vaultText(VaultRes.string.ui_body_text_14sp), style = Body, color = Color.White)
        Text(vaultText(VaultRes.string.ui_caption_12sp), style = Caption, color = Color.White.copy(alpha = 0.7f))
    }
}
