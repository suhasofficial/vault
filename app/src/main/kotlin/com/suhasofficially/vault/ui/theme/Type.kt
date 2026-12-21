package com.suhasofficially.vault.ui.theme

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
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

private fun vaultText(
    size: androidx.compose.ui.unit.TextUnit,
    weight: FontWeight,
    tracking: androidx.compose.ui.unit.TextUnit = 0.sp
) = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = weight,
    fontSize = size,
    lineHeight = size * 1.2f,
    letterSpacing = tracking,
    platformStyle = PlatformTextStyle(includeFontPadding = false)
)

val Typography = Typography(
    displayLarge = vaultText(57.sp, FontWeight.Bold, (-0.25).sp),
    displayMedium = vaultText(45.sp, FontWeight.Bold),
    displaySmall = vaultText(36.sp, FontWeight.Bold),
    headlineLarge = vaultText(32.sp, FontWeight.Bold, (-0.25).sp),
    headlineMedium = vaultText(28.sp, FontWeight.Bold),
    headlineSmall = vaultText(24.sp, FontWeight.SemiBold),
    titleLarge = vaultText(22.sp, FontWeight.SemiBold),
    titleMedium = vaultText(18.sp, FontWeight.SemiBold),
    titleSmall = vaultText(16.sp, FontWeight.SemiBold),
    bodyLarge = vaultText(14.sp, FontWeight.Normal),
    bodyMedium = vaultText(14.sp, FontWeight.Normal),
    bodySmall = vaultText(12.sp, FontWeight.Normal),
    labelLarge = vaultText(14.sp, FontWeight.SemiBold),
    labelMedium = vaultText(12.sp, FontWeight.Medium, 0.2.sp),
    labelSmall = vaultText(11.sp, FontWeight.Medium, 0.3.sp)
)

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun TypographyPreview() {
    Column(Modifier.padding(16.dp)) {
        Text(vaultText(VaultRes.string.ui_screen_title), style = Typography.headlineMedium, color = Color.White)
        Text(vaultText(VaultRes.string.ui_section_title), style = Typography.titleMedium, color = Color.White)
        Text(vaultText(VaultRes.string.ui_small_label), style = Typography.labelSmall, color = VaultIncome)
        Text(vaultText(VaultRes.string.ui_body_and_caption), style = Typography.bodyMedium, color = Color.White)
    }
}
