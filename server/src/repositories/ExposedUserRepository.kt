package repositories

import models.User
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.inSubQuery
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.suspendTransaction
import org.jetbrains.exposed.v1.jdbc.update
import tables.CarTable
import tables.LocationTable
import tables.PhotoTable
import tables.ProblemReportTable
import tables.ReservationTable
import tables.RideTable
import tables.UserTable

class ExposedUserRepository : UserRepository {

    override suspend fun findByEmail(email: String): User? = suspendTransaction {
        UserTable.selectAll().where { UserTable.email eq email }.singleOrNull()?.toUser()
    }

    override suspend fun findById(userId: Int): User? = suspendTransaction {
        UserTable.selectAll().where { UserTable.id eq userId }.singleOrNull()?.toUser()
    }

    override suspend fun userExists(userId: Int): Boolean = suspendTransaction {
        !UserTable.selectAll().where { UserTable.id eq userId }.empty()
    }

    override suspend fun create(email: String, passwordHash: String): User = suspendTransaction {
        val inserted = UserTable.insert {
            it[UserTable.email] = email
            it[UserTable.passwordHash] = passwordHash
        }
        User(id = inserted[UserTable.id], email = email, passwordHash = passwordHash)
    }

    override suspend fun updateEmail(userId: Int, email: String): Boolean = suspendTransaction {
        UserTable.update({ UserTable.id eq userId }) { it[UserTable.email] = email } > 0
    }

    override suspend fun updatePasswordHash(userId: Int, passwordHash: String): Boolean = suspendTransaction {
        UserTable.update({ UserTable.id eq userId }) { it[UserTable.passwordHash] = passwordHash } > 0
    }

    override suspend fun deleteUser(userId: Int): List<String>? = suspendTransaction {
        // Same lock order as reserving and starting a ride (car rows, then reservation rows), see deleteCar
        val _ = UserTable.selectAll().where { UserTable.id eq userId }.forUpdate().toList()
        val carIds = CarTable.selectAll().where { CarTable.userId eq userId }.forUpdate().map { it[CarTable.id] }
        val reservations = (ReservationTable.carId inList carIds) or (ReservationTable.userId eq userId)
        val _ = ReservationTable.selectAll().where { reservations }.forUpdate().toList()
        if (isInUse(reservations)) return@suspendTransaction null

        val photoFileNames = PhotoTable.select(PhotoTable.fileName)
            .where { PhotoTable.carId inList carIds }
            .map { it[PhotoTable.fileName] }
        carIds.forEach { deleteCarRows(it) }

        RideTable.deleteWhere {
            RideTable.reservationId inSubQuery ReservationTable.select(ReservationTable.id).where { ReservationTable.userId eq userId }
        }
        ReservationTable.deleteWhere { ReservationTable.userId eq userId }
        // The car's position history belongs to the car (its owner), so keep it
        LocationTable.update({ LocationTable.userId eq userId }) { it[LocationTable.userId] = null }
        ProblemReportTable.deleteWhere { ProblemReportTable.userId eq userId }
        UserTable.deleteWhere { UserTable.id eq userId }

        photoFileNames
    }

    private fun ResultRow.toUser() = User(
        id = this[UserTable.id],
        email = this[UserTable.email],
        passwordHash = this[UserTable.passwordHash],
        bonusPoints = this[UserTable.bonusPoints]
    )
}
