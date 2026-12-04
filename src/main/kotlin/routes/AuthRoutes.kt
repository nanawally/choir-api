package routes

import io.ktor.http.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.Serializable
import service.AuthService
import service.EmailService
import service.ResetResult

@Serializable
data class LoginRequest(val username: String, val password: String)

@Serializable
data class LoginResponse(val token: String)

@Serializable
data class ForgotPasswordRequest(val email: String)

@Serializable
data class ResetPasswordRequest(val token: String, val newPassword: String)

fun Route.authRoutes(emailService: EmailService?) {
    val config = application.environment.config
    val jwtSecret = config.property("jwt.secret").getString()
    val jwtIssuer = config.property("jwt.issuer").getString()
    val jwtAudience = config.property("jwt.audience").getString()

    post("/hash") {
        val req = call.receive<LoginRequest>()
        val hash = AuthService.hashPassword(req.password)
        call.respond(mapOf("hash" to hash))
    }

    post("/login") {
        val req = call.receive<LoginRequest>()
        val token = AuthService.authenticate(req.username, req.password, jwtSecret, jwtIssuer, jwtAudience)
        if (token != null) {
            call.respond(LoginResponse(token))
        } else {
            call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "Invalid credentials"))
        }
    }

    post("/auth/forgot-password") {
        val req = call.receive<ForgotPasswordRequest>()
        AuthService.requestPasswordReset(req.email, emailService)
        // Always respond success to prevent email enumeration
        call.respond(mapOf("status" to "If that email is registered, a reset link has been sent"))
    }

    post("/auth/reset-password") {
        val req = call.receive<ResetPasswordRequest>()
        when (val result = AuthService.resetPassword(req.token, req.newPassword)) {
            is ResetResult.Success -> call.respond(mapOf("status" to "Password has been reset"))
            is ResetResult.Error -> call.respond(HttpStatusCode.BadRequest, mapOf("error" to result.message))
        }
    }
}
