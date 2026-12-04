package service

import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.Serializable

@Serializable
data class ResendEmailRequest(
    val from: String,
    val to: List<String>,
    val subject: String,
    val html: String,
)

class EmailService(private val apiKey: String, private val fromAddress: String, private val baseUrl: String) {
    private val client = HttpClient(CIO) {
        install(ContentNegotiation) { json() }
    }

    suspend fun sendPasswordResetEmail(toEmail: String, token: String) {
        val resetLink = "${baseUrl}reset-password?token=$token"
        client.post("https://api.resend.com/emails") {
            header("Authorization", "Bearer $apiKey")
            contentType(ContentType.Application.Json)
            setBody(
                ResendEmailRequest(
                    from = fromAddress,
                    to = listOf(toEmail),
                    subject = "Reset your password / Återställ ditt lösenord",
                    html = """
                        <h2>Password Reset / Lösenordsåterställning</h2>
                        <p>Click the link below to reset your password. This link expires in 1 hour.</p>
                        <p>Klicka på länken nedan för att återställa ditt lösenord. Länken går ut om 1 timme.</p>
                        <p><a href="$resetLink">Reset Password / Återställ lösenord</a></p>
                        <p>If you didn't request this, you can safely ignore this email.</p>
                        <p>Om du inte begärde detta kan du ignorera detta mejl.</p>
                    """.trimIndent()
                )
            )
        }
    }
}
