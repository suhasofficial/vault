package com.suhasofficially.vault.ui

import com.suhasofficially.vault.BuildConfig
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class VaultDocumentsTest {
    private fun read(document: VaultDocument) =
        File("src/main/assets", document.asset + ".md").readText()

    @Test fun firstChangelogEntryMatchesApk() {
        val heading = readSections(read(VaultDocument.CHANGELOG)).first().title
        val version = "${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})"
        assertEquals(version, heading.substringBefore(" · "))
    }

    @Test fun allDocumentsHaveNamedReadableSections() {
        for (doc in VaultDocument.entries) {
            val sections = readSections(read(doc))
            assertTrue(doc.name, sections.isNotEmpty())
            assertTrue(doc.name, sections.all { it.title.isNotBlank() && it.body.isNotBlank() })
        }
    }

    @Test fun windowsLineEndingsAndParagraphsArePreserved() {
        val text = "# Title\r\n\r\n## First\r\n\r\nOne\r\n\r\nTwo\r\n\r\n## Second\r\nThree"
        assertEquals(listOf(DocumentSection("First", "One\n\nTwo"), DocumentSection("Second", "Three")),
            readSections(text))
    }
}
