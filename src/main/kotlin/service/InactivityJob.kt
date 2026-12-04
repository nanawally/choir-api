package service

import model.PasswordResetTokens
import model.Users
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.less
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.or
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit

object InactivityJob {

    // Users inactive for 12+ months with no warning sent yet
    suspend fun sendWarnings(emailService: EmailService) {
        val cutoff = Instant.now().minus(365, ChronoUnit.DAYS)
        val deleteDate = LocalDate.now().plusMonths(3)

        val usersToWarn = transaction {
            Users.selectAll()
                .where { Users.inactivityWarnedAt.isNull() }
                .filter { row ->
                    row[Users.email] ?: return@filter false
                    if (row[Users.isSuperUser]) return@filter false
                    if (row[Users.passwordHash] == null) return@filter false // pending accounts

                    val lastActive = row[Users.lastActiveAt]
                        ?.let { runCatching { Instant.parse(it) }.getOrNull() }

                    // If never tracked activity, skip — they predate tracking
                    if (lastActive == null) return@filter false

                    lastActive.isBefore(cutoff)
                }
                .map { it[Users.id] to it[Users.email]!! }
        }

        for ((userId, email) in usersToWarn) {
            emailService.sendInactivityWarning(email, deleteDate.toString())
            transaction {
                Users.update({ Users.id eq userId }) {
                    it[Users.inactivityWarnedAt] = Instant.now().toString()
                }
            }
        }
    }

    // Users warned 3+ months ago who are still inactive — delete user, anonymize chorist
    fun deleteInactive() {
        // Clean up expired/used password reset tokens
        transaction {
            PasswordResetTokens.deleteWhere {
                (PasswordResetTokens.used eq true) or
                        (PasswordResetTokens.expiresAt less Instant.now().toString())
            }
        }

        val warnCutoff = Instant.now().minus(90, ChronoUnit.DAYS)

        val usersToDelete = transaction {
            Users.selectAll()
                .where { Users.inactivityWarnedAt.isNotNull() }
                .filter { row ->
                    val warnedAt = Instant.parse(row[Users.inactivityWarnedAt]!!)
                    warnedAt.isBefore(warnCutoff)
                }
                .map { it[Users.id] to it[Users.choristId] }
        }

        for ((userId, choristId) in usersToDelete) {
            transaction {
                val user = Users.selectAll().where { Users.id eq userId }.singleOrNull()
                    ?: return@transaction
                val choirId = user[Users.choirId]

                if (choristId != null) {
                    // Anonymize chorist + delete user
                    ChoristService.delete(choristId, choirId, deleteUser = true)
                } else {
                    // No linked chorist — just delete the user
                    UserService.delete(userId, choirId)
                }
            }
        }
    }
}
