package com.suhasofficially.vault.ui.theme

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
        Text("VAULT SCREEN", style = ScreenTitle, color = Color.White)
        Text("SECTION TITLE", style = SectionTitle, color = Color.White)
        Text("SMALL UPPERCASE LABEL", style = Overline)
        Text("Body text 14sp", style = Body, color = Color.White)
        Text("Caption 12sp", style = Caption, color = Color.White.copy(alpha = 0.7f))
    }
}
