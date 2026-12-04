package routes

import auth.extractUserId
import io.ktor.http.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.Serializable
import service.UserService
import service.Validation

@Serializable
data class ChangePasswordRequest(val oldPassword: String, val newPassword: String)

@Serializable
data class DeleteAccountRequest(val password: String)

@Serializable
data class SetEmailRequest(val email: String?)

@Serializable
data class MeResponse(val username: String, val role: String, val email: String? = null)

fun Route.meRoutes() {
    route("/me") {
        get {
            val userId = extractUserId()
            val user = UserService.getById(userId)
                ?: return@get call.respond(HttpStatusCode.NotFound)
            UserService.touchActivity(userId)
            call.respond(MeResponse(user.username, user.role, user.email))
        }

        put("/password") {
            val userId = extractUserId()
            val req = call.receive<ChangePasswordRequest>()
            Validation.validatePassword(req.newPassword)?.let { error ->
                call.respond(HttpStatusCode.BadRequest, mapOf("error" to error))
                return@put
            }
            if (!UserService.changePassword(userId, req.oldPassword, req.newPassword)) {
                call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "Current password is incorrect"))
                return@put
            }
            call.respond(mapOf("status" to "updated"))
        }

        put("/email") {
            val userId = extractUserId()
            val req = call.receive<SetEmailRequest>()
            val email = req.email?.trim()?.takeIf { it.isNotEmpty() }
            if (email != null && !Validation.validateEmail(email)) {
                call.respond(HttpStatusCode.BadRequest, mapOf("error" to "Invalid email address"))
                return@put
            }
            UserService.setEmail(userId, email)
            call.respond(mapOf("status" to "updated"))
        }

        delete {
            val userId = extractUserId()
            val req = call.receive<DeleteAccountRequest>()
            if (!UserService.deleteSelf(userId, req.password)) {
                call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "Password is incorrect"))
                return@delete
            }
            call.respond(HttpStatusCode.OK)
        }
    }
}
