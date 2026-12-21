package com.suhasofficially.vault.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import org.json.JSONObject
import java.util.UUID

// Deliberately no posting ID, date, attachment, schedule, goal, debt, loan or payment reference.
// Account/category IDs are suggestions. Deleted choices must be replaced before posting.
@Entity(tableName = "transaction_templates")
data class TransactionTemplate(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val type: String,
    val amount: Double? = null,
    val accountId: String = "",
    val categoryId: String = "",
    val destinationId: String = "",
    val note: String = "",
    val pinned: Boolean = true
) {
    fun validated(): TransactionTemplate {
        require(id.isNotBlank() && name.isNotBlank() && type in listOf("expense", "income", "transfer"))
        require(amount == null || (amount.isFinite() && amount > 0))
        require(type != "transfer" || destinationId.isBlank() || destinationId != accountId)
        return copy(name = name.trim(), categoryId = if (type == "transfer") "" else categoryId,
            destinationId = if (type == "transfer") destinationId else "")
    }

    fun toJson() = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("type", type)
        put("amount", amount ?: JSONObject.NULL)
        put("accountId", accountId)
        put("categoryId", categoryId)
        put("destinationId", destinationId)
        put("note", note)
        put("pinned", pinned)
    }

    companion object {
        fun fromJson(json: JSONObject) = TransactionTemplate(
            id = json.getString("id"), name = json.getString("name"), type = json.getString("type"),
            amount = if (json.isNull("amount")) null else json.getDouble("amount"),
            accountId = json.optString("accountId"), categoryId = json.optString("categoryId"),
            destinationId = json.optString("destinationId"), note = json.optString("note"),
            pinned = json.optBoolean("pinned", true)
        ).validated()
    }
}
