package com.suhasofficially.vault.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class Category(
    @PrimaryKey val id: String,
    val name: String,
    val icon: String,
    val type: String, // "income" or "expense"
    val color: String = "#C6FF00"
)