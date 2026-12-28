package com.suhasofficially.vault.data.model

internal const val BIN_LIFETIME = 30L * 86_400_000
// A manual repayment, a refund and a goal contribution each have a reversible
// balance effect. Openings and generated occurrences remain owned by their plans.
internal val VaultTransaction.canRecycle get() = !isOpening && !id.startsWith("bill:") &&
    recurringId == null && sharedAmount == null &&
    (historyOnly == true || pairId != null || !internalMove)

internal val VaultTransaction.canSplit get() = canRecycle && type == "expense" && pairId == null &&
    deletedAt == null && sourceIcon == null && !isPassThrough && historyOnly != true &&
    loanId == null && debtId == null && linkedGoalId == null && refundOfTransactionId == null

internal fun cents(amount: Double) = amount.toBigDecimal().movePointRight(2).longValueExact()

// First share belongs to the payer. Distribute indivisible cents in display order.
internal fun allocateShares(total: Long, weights: List<Long>): List<Long> {
    require(total > 0 && weights.isNotEmpty() && weights.all { it >= 0 })
    val sum = weights.fold(0L) { a, b -> Math.addExact(a, b) }
    require(sum > 0)
    val parts = weights.map { total.toBigInteger() * it.toBigInteger() / sum.toBigInteger() }
    var extra = total - parts.sumOf { it.toLong() }
    return parts.mapIndexed { i, value ->
        value.toLong() + if (weights[i] > 0 && extra > 0) { extra--; 1L } else 0L
    }
}

data class SplitDraft(val total: Double, val shares: Map<String, Long>, val due: String,
                      val mode: String = "AMOUNT", val inputs: List<String> = emptyList(),
                      val phones: Map<String,String> = emptyMap()) : java.io.Serializable

internal enum class ShareMode { EQUAL, PERCENT, AMOUNT }

internal data class Allocation(val parts: List<Long>, val excess: Long = 0, val percentLeft: Long? = null)

// Inputs are hundredths of a percent or minor currency units. The payer always owns
// the unassigned share. A full 100% allocation gives the payer exactly zero.
internal fun allocation(total: Long, mode: ShareMode, inputs: List<Long>): Allocation {
    require(total > 0 && inputs.size in 1..50 && inputs.all { it >= 0 })
    if (mode == ShareMode.EQUAL) return Allocation(allocateShares(total,List(inputs.size + 1) { 1L }))
    val scale = if (mode == ShareMode.PERCENT) 10000L else total
    val used = inputs.fold(0L) { sum,part -> Math.addExact(sum,part) }
    if (used > scale) return Allocation(emptyList(),used - scale)
    val weights = listOf(scale - used) + inputs
    return if (mode == ShareMode.PERCENT) Allocation(allocateShares(total,weights),percentLeft = scale - used)
        else Allocation(weights)
}
