package routes

import auth.extractChoirId
import auth.requirePermission
import io.ktor.http.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.Serializable
import service.TermPlanService
import java.util.*

@Serializable
data class CreatePlanRequest(val name: String)

@Serializable
data class RenamePlanRequest(val name: String)

@Serializable
data class UpdateSessionRequest(
    val date: String? = null,
    val eventType: String? = null,
    val timeFrom: String? = null,
    val timeTo: String? = null,
    val venue: String? = null,
)

@Serializable
data class UpdateFocusItemRequest(val songId: String? = null, val comment: String? = null)

@Serializable
data class ReorderRequest(val ids: List<String>)

@Serializable
data class PlanResponse(val id: String, val name: String, val createdAt: String)

@Serializable
data class SessionResponse(val id: String, val planId: String, val sortOrder: Int, val date: String? = null, val eventType: String? = null, val timeFrom: String? = null, val timeTo: String? = null, val venue: String? = null)

@Serializable
data class FocusItemResponse(val id: String, val sessionId: String, val sortOrder: Int, val songId: String? = null, val songName: String? = null, val comment: String? = null)

@Serializable
data class SessionWithFocusResponse(val session: SessionResponse, val focusItems: List<FocusItemResponse>)

@Serializable
data class PlanWithSessionsResponse(val plan: PlanResponse, val sessions: List<SessionWithFocusResponse>)

fun Route.termPlanRoutes() {
    route("/term-plans") {
        get {
            if (!requirePermission("term_plan", "view")) return@get
            val choirId = extractChoirId()
            call.respond(TermPlanService.listPlans(choirId).map { it.toResponse() })
        }

        post {
            if (!requirePermission("term_plan", "edit")) return@post
            val choirId = extractChoirId()
            val req = call.receive<CreatePlanRequest>()
            val plan = TermPlanService.createPlan(choirId, req.name)
            call.respond(HttpStatusCode.Created, plan.toResponse())
        }

        get("/{id}") {
            if (!requirePermission("term_plan", "view")) return@get
            val id = UUID.fromString(call.parameters["id"])
            val result = TermPlanService.getPlanWithSessions(id)
            if (result != null) {
                call.respond(result.toResponse())
            } else {
                call.respond(HttpStatusCode.NotFound)
            }
        }

        put("/{id}/name") {
            if (!requirePermission("term_plan", "edit")) return@put
            val id = UUID.fromString(call.parameters["id"])
            val req = call.receive<RenamePlanRequest>()
            respondOkOrNotFound(TermPlanService.renamePlan(id, req.name))
        }

        delete("/{id}") {
            if (!requirePermission("term_plan", "delete")) return@delete
            val id = UUID.fromString(call.parameters["id"])
            respondOkOrNotFound(TermPlanService.deletePlan(id))
        }

        // --- Sessions ---

        post("/{planId}/sessions") {
            if (!requirePermission("term_plan", "edit")) return@post
            val planId = UUID.fromString(call.parameters["planId"])
            val session = TermPlanService.createSession(planId)
            call.respond(HttpStatusCode.Created, session.toResponse())
        }

        put("/{planId}/sessions/order") {
            if (!requirePermission("term_plan", "edit")) return@put
            val planId = UUID.fromString(call.parameters["planId"])
            val req = call.receive<ReorderRequest>()
            TermPlanService.reorderSessions(planId, req.ids.map { UUID.fromString(it) })
            call.respond(HttpStatusCode.OK)
        }
    }

    route("/term-plan-sessions") {
        put("/{id}") {
            if (!requirePermission("term_plan", "edit")) return@put
            val id = UUID.fromString(call.parameters["id"])
            val req = call.receive<UpdateSessionRequest>()
            respondOkOrNotFound(TermPlanService.updateSession(id, req.date, req.eventType, req.timeFrom, req.timeTo, req.venue))
        }

        delete("/{id}") {
            if (!requirePermission("term_plan", "edit")) return@delete
            val id = UUID.fromString(call.parameters["id"])
            respondOkOrNotFound(TermPlanService.deleteSession(id))
        }

        // --- Focus Items ---

        post("/{sessionId}/focus-items") {
            if (!requirePermission("term_plan", "edit")) return@post
            val sessionId = UUID.fromString(call.parameters["sessionId"])
            val item = TermPlanService.createFocusItem(sessionId)
            call.respond(HttpStatusCode.Created, item.toResponse())
        }

        put("/{sessionId}/focus-items/order") {
            if (!requirePermission("term_plan", "edit")) return@put
            val sessionId = UUID.fromString(call.parameters["sessionId"])
            val req = call.receive<ReorderRequest>()
            TermPlanService.reorderFocusItems(sessionId, req.ids.map { UUID.fromString(it) })
            call.respond(HttpStatusCode.OK)
        }
    }

    route("/term-plan-focus-items") {
        put("/{id}") {
            if (!requirePermission("term_plan", "edit")) return@put
            val id = UUID.fromString(call.parameters["id"])
            val req = call.receive<UpdateFocusItemRequest>()
            respondOkOrNotFound(TermPlanService.updateFocusItem(id, req.songId?.let { UUID.fromString(it) }, req.comment))
        }

        delete("/{id}") {
            if (!requirePermission("term_plan", "edit")) return@delete
            val id = UUID.fromString(call.parameters["id"])
            respondOkOrNotFound(TermPlanService.deleteFocusItem(id))
        }
    }
}

// --- Response mappers ---

private fun service.PlanDTO.toResponse() = PlanResponse(id.toString(), name, createdAt)

private fun service.SessionDTO.toResponse() = SessionResponse(id.toString(), planId.toString(), sortOrder, date, eventType, timeFrom, timeTo, venue)

private fun service.FocusItemDTO.toResponse() = FocusItemResponse(id.toString(), sessionId.toString(), sortOrder, songId?.toString(), songName, comment)

private fun service.PlanWithSessionsDTO.toResponse() = PlanWithSessionsResponse(
    plan.toResponse(),
    sessions.map { SessionWithFocusResponse(it.session.toResponse(), it.focusItems.map { fi -> fi.toResponse() }) }
)
