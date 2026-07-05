package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "holdings", primaryKeys = ["symbol", "isReal"])
data class HoldingEntity(
    val symbol: String,
    val isReal: Boolean = false,
    val companyName: String,
    val quantity: Int,
    val avgPrice: Double
)

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val symbol: String,
    val type: String, // "BUY" or "SELL"
    val quantity: Int,
    val price: Double,
    val timestamp: Long = System.currentTimeMillis(),
    val isReal: Boolean = false
)

@Entity(tableName = "watchlist")
data class WatchlistEntity(
    @PrimaryKey val symbol: String
)

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val cashBalance: Double = 500000.0, // Backwards-compatible active balance
    val demoCashBalance: Double = 500000.0,
    val realCashBalance: Double = 0.0,
    val isRealMode: Boolean = false,
    val fullName: String = "Kimathi Martin",
    val email: String = "kimathimartin337@gmail.com",
    val phone: String = "0712345678",
    val cdscAccount: String = "CDSC-2026-X89"
)
