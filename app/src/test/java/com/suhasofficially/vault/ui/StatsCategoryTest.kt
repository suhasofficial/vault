package com.suhasofficially.vault.ui

import com.suhasofficially.vault.data.model.Category
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StatsCategoryTest {
    private val expense = Category("a", "Travel", "car", "expense", "#3F51B5")
    private val income = Category("b", "Travel", "work", "income", "#4CAF50")
    private val categories = listOf(income, expense)

    @Test fun sameNameUsesTheSelectedTransactionType() {
        assertEquals(expense, categories.categoryForStats("Travel", "expense"))
        assertEquals(income, categories.reversed().categoryForStats("Travel", "income"))
    }

    @Test fun legacyNamesCanMatchWithoutCaseOrWhitespace() {
        assertEquals(expense, categories.categoryForStats("  TRAVEL ", "Expense"))
    }

    @Test fun exactNameWinsAndAmbiguousFallbackDoesNotGuess() {
        val duplicate = expense.copy(id = "c", name = "TRAVEL", color = "#FFC107")
        val list = categories + duplicate
        assertEquals(duplicate, list.categoryForStats("TRAVEL", "expense"))
        assertNull(list.categoryForStats("travel", "expense"))
    }

    @Test fun missingCategoryNeverBorrowsFromOtherType() {
        assertNull(listOf(income).categoryForStats("Travel", "expense"))
        assertNull(categories.categoryForStats("Deleted", "expense"))
    }
}
