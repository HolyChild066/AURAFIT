package com.aurafit.app.data.database.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "accounts",
    indices = [Index(value = ["email"], unique = true)]
)
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val accountId: Long = 0,
    val fullName: String,
    val email: String,
    val passwordSalt: String,
    val passwordHash: String,
    val authProvider: String = "email", // "email", "apple", "google"
    val ageYears: Int = 22,
    val isTeenMode: Boolean = false,
    val parqCleared: Boolean = true,
    val hasCompletedOnboarding: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
