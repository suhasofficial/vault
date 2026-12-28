package com.suhasofficially.vault.data

import androidx.room.withTransaction
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.Category
import kotlinx.coroutines.flow.first

internal data class CategoryChange(
    val before: Category,
    val after: Category?,
    val merge: Category?,
    val entries: Int,
    val budgets: Int,
    val bills: Int,
    val rules: Int,
    val templates: Int,
    val blocked: Int?
)

private fun Category.matches(other: Category) =
    type.equals(other.type, true) && name.trim().equals(other.name.trim(), true)

internal class DuplicateCategory : IllegalArgumentException()

internal suspend fun AppDatabase.createUniqueCategory(category: Category): String = withTransaction {
    require(category.name.isNotBlank())
    if (categoryDao().getAll().first().any {
        it.id == category.id || it.matches(category)
    }) throw DuplicateCategory()
    categoryDao().insert(category.copy(name = category.name.trim()))
    category.id
}

internal suspend fun AppDatabase.reviewCategory(before: Category, after: Category?) =
    withTransaction { inspectCategory(before, after) }

private suspend fun AppDatabase.inspectCategory(before: Category, after: Category?): CategoryChange {
    val dao = categoryDao()
    val all = dao.getAll().first()
    check(before in all)
    require(after == null || (after.id == before.id && after.name.isNotBlank()))
    val others = all.filter { it.id != before.id }
    val targets = others.filter { after != null && it.matches(after) }
    val merge = targets.singleOrNull()
    val kind = before.type.lowercase()
    val name = before.name
    val expenses = kind == "expense"
    val entries = dao.entries(name, kind)
    val budgets = if (expenses) dao.budgets(name) else 0
    val bills = if (expenses) dao.bills(name) else 0
    val rules = dao.schedules(name, kind)
    val templates = dao.templates(before.id)
    val used = entries + budgets + bills + rules + templates > 0
    val target = merge ?: after
    val blocked = when {
        after == null && used -> R.string.category_in_use
        after == null -> null
        used && !after.type.equals(kind, true) -> R.string.category_in_use_type
        targets.size > 1 || others.any { it.name == name && it.matches(before) } ->
            R.string.category_ambiguous
        expenses && target != null && name != target.name && budgets + dao.budgets(target.name) > 1 ->
            R.string.category_budget_conflict
        else -> null
    }
    return CategoryChange(before, after, merge, entries, budgets, bills, rules, templates, blocked)
}

// Repeat the preview under the writer lock. The user must see a new preview if its counts
// or destination changed. No reposting, balance deltas, or new history IDs are involved.
internal suspend fun AppDatabase.applyCategory(change: CategoryChange) = withTransaction {
    val old = change.before
    val next = change.after
    check(change.blocked == null && inspectCategory(old, next) == change)
    val dao = categoryDao()
    val target = change.merge ?: next
    if (target != null && old.name != target.name) {
        val kind = old.type.lowercase()
        dao.renameEntries(old.name, kind, target.name)
        dao.renameSchedules(old.name, kind, target.name)
        if (kind == "expense") {
            dao.renameBills(old.name, target.name)
            dao.renameBudgets(old.name, target.name)
        }
    }
    if (change.merge != null) dao.moveTemplates(old.id, change.merge.id)
    if (next == null || change.merge != null) dao.delete(old) else dao.insert(next)
}
