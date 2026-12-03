package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

val VaultShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp)
)

val VaultCardShape = RoundedCornerShape(24.dp)
val VaultRowShape = RoundedCornerShape(16.dp)

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun VaultShapesPreview() {
    Row(
        modifier = Modifier.padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        androidx.compose.foundation.layout.Box(
            Modifier.size(56.dp).background(VaultSurfaceElevated, VaultCardShape)
        )
        androidx.compose.foundation.layout.Box(
            Modifier.size(56.dp).background(VaultSurfaceElevated, VaultRowShape)
        )
    }
}
