package com.suhasofficially.vault

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.suhasofficially.vault.ui.parseReleaseNotes
import org.junit.Assert.*
import org.junit.Test

class ReleaseNotesTest {
    @Test fun githubNotesAreRichTextWithoutMarkup() {
        val lines = parseReleaseNotes("## Vault v1.5.1\r\n\r\n### ✨ What's changed\r\n" +
            "- **Archive:** keep your `SBI` history[cite: 4].\r\n" +
            "- ***Faster*** start and ~~old~~ new icons.\r\n  - [Changes](https://github.com/suhasofficial/vault)")
        assertEquals(listOf(2,3,0,0,0), lines.map { it.heading })
        assertEquals("Archive: keep your SBI history.", lines[2].text.text)
        assertEquals("•", lines[2].marker)
        assertTrue(lines[2].text.spanStyles.any { it.item.fontWeight == FontWeight.Bold })
        assertTrue(lines[2].text.spanStyles.any { it.item.fontFamily == FontFamily.Monospace })
        assertTrue(lines[3].text.spanStyles.any { it.item.fontStyle == FontStyle.Italic })
        assertTrue(lines[3].text.spanStyles.any { it.item.textDecoration == TextDecoration.LineThrough })
        assertEquals(1, lines[4].indent)
        assertEquals("Changes", lines[4].text.text)
    }

    @Test fun untrustedLinksAndImagesStayInertAndCodeRemainsLiteral() {
        val lines = parseReleaseNotes("3. [Download](intent://invalid)\n4. ![Image](https://invalid.example/photo)\n\n" +
            "---\n\n<script>bad()</script>\n\n```kt\n## **literal**\n```")
        assertEquals(listOf("3.", "4."), lines.take(2).map { it.marker })
        assertEquals(listOf("Download","Image","","## **literal**"), lines.map { it.text.text })
        assertTrue(lines[2].rule)
        assertTrue(lines.all { it.text.getStringAnnotations(0, it.text.length).isEmpty() })
        assertTrue(parseReleaseNotes("").isEmpty())
    }
}
