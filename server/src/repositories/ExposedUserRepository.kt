package repositories

import models.User
import mappers.toUser
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.suspendTransaction
import tables.UserTable

class ExposedUserRepository : UserRepository {

    override suspend fun getUserByEmail(email: String): User? = suspendTransaction {
        UserTable.selectAll().where { UserTable.email eq email }.singleOrNull()?.toUser()
    }

    override suspend fun getUserById(userId: Int): User? = suspendTransaction {
        UserTable.selectAll().where { UserTable.id eq userId }.singleOrNull()?.toUser()
    }

    override suspend fun userExists(userId: Int): Boolean = suspendTransaction {
        !UserTable.selectAll().where { UserTable.id eq userId }.empty()
    }

    override suspend fun createUser(email: String, passwordHash: String): User = suspendTransaction {
        val inserted = UserTable.insert {
            it[UserTable.email] = email
            it[UserTable.passwordHash] = passwordHash
        }
        User(id = inserted[UserTable.id], email = email, passwordHash = passwordHash)
    }
}
