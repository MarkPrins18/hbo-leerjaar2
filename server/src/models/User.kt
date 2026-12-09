package models

data class User(
    val id: Int,
    val email: String,
    val passwordHash: String,
    val bonusPoints: Int = 0
)
