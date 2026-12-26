package com.suhasofficially.vault.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.suhasofficially.vault.ui.theme.VaultTheme
import com.suhasofficially.vault.R
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GuideReaderTest {
    @get:Rule val rule = createComposeRule()

    private val app get() = InstrumentationRegistry.getInstrumentation().targetContext
    private fun node(id: Int) = rule.onNodeWithText(app.getString(id))

    @Test fun openPdfAndSwitchToAccessibleTextOnSamePage() {
        val guide = VaultDocument.GUIDE
        val assets = InstrumentationRegistry.getInstrumentation().targetContext.assets
        val sections = assets.open(guide.asset + ".md").bufferedReader().use { readSections(it.readText()) }
        rule.setContent { VaultTheme(darkTheme = true) { DocumentLink(guide, Icons.Default.MenuBook) } }
        rule.onNodeWithText(InstrumentationRegistry.getInstrumentation().targetContext.getString(guide.title)).performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithText(sections.first().title).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText(sections.first().title).assertIsDisplayed()
        node(R.string.choice_pdf).performClick()
        sections.forEachIndexed { index, section ->
            if (index > 0) rule.onNodeWithContentDescription(app.getString(R.string.ui_next_page)).performClick()
            val page = "guidePdfPage-${index + 1}"
            rule.waitUntil(10_000) { rule.onAllNodesWithTag(page).fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithTag(page).assertIsDisplayed().assert(hasContentDescription(section.title, substring = true))
        }
        rule.onNodeWithContentDescription(app.getString(R.string.ui_next_page)).assertIsNotEnabled()
        node(R.string.choice_text).performClick()
        rule.onNodeWithText(sections.last().title).assertIsDisplayed()
        rule.onNodeWithContentDescription(app.getString(R.string.ui_back)).performClick()
        rule.onNodeWithText(InstrumentationRegistry.getInstrumentation().targetContext.getString(guide.title)).assertIsDisplayed()
    }

    @Test fun guidePdfScrollsJumpsAndKeepsTheTopicInText() {
        val guide = VaultDocument.GUIDE
        val topics = app.assets.open(guide.asset + ".md").bufferedReader().use { readSections(it.readText()) }
        fun waitPage(page: Int) {
            val tag = "guidePdfPage-$page"
            rule.waitUntil(15000) { rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithTag(tag).assertIsDisplayed()
        }
        rule.setContent { VaultTheme { DocumentLink(guide, androidx.compose.material.icons.Icons.Default.MenuBook) } }
        node(guide.title).performClick()
        rule.waitUntil(10000) { rule.onAllNodesWithText(topics.first().title).fetchSemanticsNodes().isNotEmpty() }
        node(R.string.choice_pdf).performClick()
        waitPage(1)
        val pages = rule.onNodeWithTag("guidePages")
        pages.performTouchInput { swipeUp(startY = height * .85f, endY = height * .15f, durationMillis = 700) }
        rule.waitForIdle()
        pages.performScrollToIndex(1)
        waitPage(2)
        rule.onNodeWithContentDescription(app.getString(R.string.ui_next_page)).performClick()
        waitPage(3)
        rule.onNodeWithContentDescription(app.getString(R.string.ui_choose_a_topic)).performClick()
        rule.onNode(hasSetTextAction()).performTextInput(topics.last().title.take(10))
        rule.onNodeWithText(topics.last().title).assertHasClickAction().performClick()
        waitPage(topics.size)
        rule.onNodeWithContentDescription(app.getString(R.string.ui_next_page)).assertIsNotEnabled()
        node(R.string.choice_text).performClick()
        rule.onNodeWithText(topics.last().title).assertIsDisplayed()
        rule.onNodeWithContentDescription(app.getString(R.string.ui_previous_page)).performClick()
        rule.onNodeWithText(topics[topics.lastIndex - 1].title).assertIsDisplayed()
    }

    @Test fun guidePageCountMatchesTopicsAndAllPagesRender() {
        val topics = app.assets.open(VaultDocument.GUIDE.asset + ".md").bufferedReader().use { readSections(it.readText()) }
        assertTrue(topics.size >= 36)
        GuidePdf.open(app).use { book ->
            assertEquals(topics.size, book.count)
            val checksums = mutableSetOf<Long>()
            repeat(book.count) { index ->
                val bitmap = book.render(index, 210)
                val buffer = java.nio.ByteBuffer.allocate(bitmap.byteCount)
                bitmap.copyPixelsToBuffer(buffer)
                bitmap.recycle()
                val crc = java.util.zip.CRC32().apply { update(buffer.array()) }.value
                assertTrue("Repeated or empty page at ${index + 1}", checksums.add(crc))
            }
        }
    }
}
