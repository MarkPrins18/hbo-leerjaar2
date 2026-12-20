package mappers

import models.User
import org.jetbrains.exposed.v1.core.ResultRow
import tables.UserTable

fun ResultRow.toUser(): User = User(
    id = this[UserTable.id],
    email = this[UserTable.email],
    passwordHash = this[UserTable.passwordHash],
    bonusPoints = this[UserTable.bonusPoints]
)
