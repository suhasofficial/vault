package com.suhasofficially.vault.data

import android.content.SharedPreferences
import com.suhasofficially.vault.data.model.Category
import com.suhasofficially.vault.data.model.VaultTransaction
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

private fun String.normalMerchant() = trim().lowercase(Locale.ROOT)

internal data class MerchantRule(val merchant: String, val type: String, val categoryId: String) {
    fun matches(name: String, direction: String) =
        direction == type && merchant.normalMerchant() == name.normalMerchant()
}

// Use the same bounded, newest-first lookup as the existing merchant chips. Do not learn
// from imported history, transfers, refunds, or plan-generated rows.
internal fun ruleOffer(name: String, type: String, recent: List<VaultTransaction>, categories: List<Category>): MerchantRule? {
    if (name.trim().length < 2 || type !in setOf("expense", "income")) return null
    val exact = recent.asSequence().filter { it.type == type && it.name.normalMerchant() == name.normalMerchant() &&
        it.sourceIcon == null && it.historyOnly != true && !it.isPassThrough && it.pairId == null &&
        it.deletedAt == null && it.loanId == null && it.debtId == null && it.linkedGoalId == null &&
        it.recurringId == null && it.refundOfTransactionId == null && it.sharedAmount == null }
        .take(3).toList()
    if (exact.size != 3) return null
    val category = categories.singleOrNull { c -> c.type == type && exact.all { it.category == c.name } }
        ?: return null
    return MerchantRule(exact.first().name.trim(), type, category.id)
}

internal class MerchantRules(private val prefs: SharedPreferences) {
    private val key = "merchant.rules"
    private val state = MutableStateFlow(prefs.getStringSet(key, null).orEmpty().mapNotNull {
        runCatching {
            val item = JSONArray(it)
            MerchantRule(item.getString(0), item.getString(1), item.getString(2))
        }.getOrNull()
    }.sortedBy { it.merchant.normalMerchant() })
    val all = state.asStateFlow()

    @Synchronized fun remember(rule: MerchantRule) {
        save(state.value.filterNot { it.matches(rule.merchant, rule.type) } + rule)
    }
    @Synchronized fun forget(rule: MerchantRule) = save(state.value - rule)
    @Synchronized fun clear() = save(emptyList())
    @Synchronized fun categoryChanged(change: CategoryChange) {
        if (change.merge == null && change.after?.type == change.before.type) return
        save(state.value.mapNotNull { rule ->
            if (rule.categoryId != change.before.id) rule
            else change.merge?.takeIf { it.type == rule.type }?.let { rule.copy(categoryId = it.id) }
        })
    }
    private fun save(rules: List<MerchantRule>) {
        prefs.edit().putStringSet(key, rules.mapTo(mutableSetOf()) {
            JSONArray().put(it.merchant).put(it.type).put(it.categoryId).toString()
        }).apply()
        state.value = rules
    }
}
