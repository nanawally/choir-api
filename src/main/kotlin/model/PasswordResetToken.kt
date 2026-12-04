package model

import org.jetbrains.exposed.sql.Table

object PasswordResetTokens : Table("password_reset_tokens") {
    val id = uuid("id").autoGenerate()
    val userId = uuid("user_id").references(Users.id)
    val token = varchar("token", 64).uniqueIndex()
    val expiresAt = varchar("expires_at", 50)
    val used = bool("used").default(false)

    override val primaryKey = PrimaryKey(id)
}
