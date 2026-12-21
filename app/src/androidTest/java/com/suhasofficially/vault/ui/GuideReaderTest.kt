package com.suhasofficially.vault.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.suhasofficially.vault.ui.theme.VaultTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GuideReaderTest {
    @get:Rule val rule = createComposeRule()

    @Test fun openPdfAndSwitchToAccessibleTextOnSamePage() {
        val guide = VaultDocument.GUIDE
        val assets = InstrumentationRegistry.getInstrumentation().targetContext.assets
        val sections = assets.open(guide.asset + ".md").bufferedReader().use { readSections(it.readText()) }
        rule.setContent { VaultTheme(darkTheme = true) { DocumentLink(guide, Icons.Default.MenuBook) } }
        rule.onNodeWithText(InstrumentationRegistry.getInstrumentation().targetContext.getString(guide.title)).performClick()
        sections.forEachIndexed { index, section ->
            if (index > 0) rule.onNodeWithContentDescription("Next page").performClick()
            rule.waitUntil(10_000) {
                rule.onAllNodesWithContentDescription(section.title + ".", substring = true)
                    .fetchSemanticsNodes().isNotEmpty()
            }
        }
        rule.onNodeWithContentDescription("Next page").assertIsNotEnabled()
        rule.onNodeWithText("Text").performClick()
        rule.onNodeWithText(sections.last().title).assertIsDisplayed()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithText(InstrumentationRegistry.getInstrumentation().targetContext.getString(guide.title)).assertIsDisplayed()
    }
}
