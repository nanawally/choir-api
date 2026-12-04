package service

import auth.JwtConfig
import model.PasswordResetTokens
import model.Users
import org.jetbrains.exposed.sql.LowerCase
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import org.mindrot.jbcrypt.BCrypt
import java.time.Instant
import java.util.*

sealed class ResetResult {
    data object Success : ResetResult()
    data class Error(val message: String) : ResetResult()
}

object AuthService {

    fun authenticate(username: String, password: String, jwtSecret: String, jwtIssuer: String, jwtAudience: String): String? {
        val user = transaction {
            Users.selectAll()
                .where { LowerCase(Users.username) eq username.lowercase() }
                .singleOrNull()
        } ?: return null

        val hash = user[Users.passwordHash] ?: return null // pending account, cannot log in
        if (!BCrypt.checkpw(password, hash)) return null

        return JwtConfig.generateToken(
            userId = user[Users.id].toString(),
            role = user[Users.role],
            choirId = user[Users.choirId].toString(),
            secret = jwtSecret,
            issuer = jwtIssuer,
            audience = jwtAudience,
        )
    }

    suspend fun requestPasswordReset(email: String, emailService: EmailService?): Boolean {
        if (emailService == null) return false
        val user = transaction {
            Users.selectAll()
                .where { LowerCase(Users.email) eq email.lowercase() }
                .singleOrNull()
        } ?: return false

        val token = UUID.randomUUID().toString().replace("-", "")
        val expiresAt = Instant.now().plusSeconds(3600).toString()

        transaction {
            PasswordResetTokens.insert {
                it[PasswordResetTokens.userId] = user[Users.id]
                it[PasswordResetTokens.token] = token
                it[PasswordResetTokens.expiresAt] = expiresAt
            }
        }

        emailService.sendPasswordResetEmail(user[Users.email]!!, token)
        return true
    }

    fun resetPassword(token: String, newPassword: String): ResetResult {
        Validation.validatePassword(newPassword)?.let { return ResetResult.Error(it) }

        val tokenRow = transaction {
            PasswordResetTokens.selectAll()
                .where { PasswordResetTokens.token eq token }
                .singleOrNull()
        }

        if (tokenRow == null || tokenRow[PasswordResetTokens.used]) {
            return ResetResult.Error("Invalid or expired token")
        }

        val expiresAt = Instant.parse(tokenRow[PasswordResetTokens.expiresAt])
        if (Instant.now().isAfter(expiresAt)) {
            return ResetResult.Error("Invalid or expired token")
        }

        val newHash = hashPassword(newPassword)
        transaction {
            Users.update({ Users.id eq tokenRow[PasswordResetTokens.userId] }) {
                it[Users.passwordHash] = newHash
                it[Users.setupToken] = null
                it[Users.setupTokenExpiresAt] = null
            }
            PasswordResetTokens.update({ PasswordResetTokens.id eq tokenRow[PasswordResetTokens.id] }) {
                it[used] = true
            }
        }

        return ResetResult.Success
    }

    fun hashPassword(password: String): String = BCrypt.hashpw(password, BCrypt.gensalt())
}
