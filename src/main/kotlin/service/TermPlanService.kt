package service

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import model.RehearsalPlans
import model.RehearsalSessions
import model.SessionFocusItems
import model.Songs
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.transactions.transaction
import java.util.*

data class PlanDTO(val id: UUID, val name: String, val createdAt: String)
data class SessionDTO(val id: UUID, val planId: UUID, val sortOrder: Int, val date: String?, val eventType: String?, val timeFrom: String?, val timeTo: String?, val venue: String?)
data class FocusItemDTO(val id: UUID, val sessionId: UUID, val sortOrder: Int, val songId: UUID?, val songName: String?, val comment: String?)
data class SessionWithFocusDTO(val session: SessionDTO, val focusItems: List<FocusItemDTO>)
data class PlanWithSessionsDTO(val plan: PlanDTO, val sessions: List<SessionWithFocusDTO>)

object TermPlanService {

    // --- Plans ---

    fun listPlans(choirId: UUID): List<PlanDTO> = transaction {
        RehearsalPlans.selectAll()
            .where { RehearsalPlans.choirId eq choirId }
            .orderBy(RehearsalPlans.createdAt, SortOrder.DESC)
            .map { PlanDTO(it[RehearsalPlans.id], it[RehearsalPlans.name], it[RehearsalPlans.createdAt]) }
    }

    fun createPlan(choirId: UUID, name: String): PlanDTO = transaction {
        val id = RehearsalPlans.insert {
            it[RehearsalPlans.choirId] = choirId
            it[RehearsalPlans.name] = name
        } get RehearsalPlans.id

        val row = RehearsalPlans.selectAll().where { RehearsalPlans.id eq id }.first()
        PlanDTO(id, name, row[RehearsalPlans.createdAt])
    }

    fun renamePlan(planId: UUID, name: String): Boolean = transaction {
        RehearsalPlans.update({ RehearsalPlans.id eq planId }) {
            it[RehearsalPlans.name] = name
        } > 0
    }

    fun deletePlan(planId: UUID): Boolean = transaction {
        RehearsalPlans.deleteWhere { RehearsalPlans.id eq planId } > 0
    }

    fun getPlanWithSessions(planId: UUID): PlanWithSessionsDTO? = transaction {
        val plan = RehearsalPlans.selectAll()
            .where { RehearsalPlans.id eq planId }
            .firstOrNull() ?: return@transaction null

        val sessions = RehearsalSessions.selectAll()
            .where { RehearsalSessions.planId eq planId }
            .orderBy(RehearsalSessions.sortOrder)
            .map { s ->
                SessionDTO(
                    s[RehearsalSessions.id], s[RehearsalSessions.planId], s[RehearsalSessions.sortOrder],
                    s[RehearsalSessions.date], s[RehearsalSessions.eventType],
                    s[RehearsalSessions.timeFrom], s[RehearsalSessions.timeTo], s[RehearsalSessions.venue]
                )
            }

        val sessionIds = sessions.map { it.id }
        val focusItems = if (sessionIds.isEmpty()) emptyList() else {
            (SessionFocusItems leftJoin Songs)
                .selectAll()
                .where { SessionFocusItems.sessionId inList sessionIds }
                .orderBy(SessionFocusItems.sortOrder)
                .map { fi ->
                    FocusItemDTO(
                        fi[SessionFocusItems.id], fi[SessionFocusItems.sessionId], fi[SessionFocusItems.sortOrder],
                        fi[SessionFocusItems.songId], fi.getOrNull(Songs.name), fi[SessionFocusItems.comment]
                    )
                }
        }

        val focusBySession = focusItems.groupBy { it.sessionId }
        val sessionsWithFocus = sessions.map { s ->
            SessionWithFocusDTO(s, focusBySession[s.id] ?: emptyList())
        }

        PlanWithSessionsDTO(
            PlanDTO(plan[RehearsalPlans.id], plan[RehearsalPlans.name], plan[RehearsalPlans.createdAt]),
            sessionsWithFocus
        )
    }

    // --- Sessions ---

    fun createSession(planId: UUID): SessionDTO = transaction {
        val nextOrder = RehearsalSessions.selectAll()
            .where { RehearsalSessions.planId eq planId }
            .count().toInt()

        val id = RehearsalSessions.insert {
            it[RehearsalSessions.planId] = planId
            it[sortOrder] = nextOrder
        } get RehearsalSessions.id

        SessionDTO(id, planId, nextOrder, null, null, null, null, null)
    }

    fun patchSession(sessionId: UUID, fields: JsonObject): Boolean = transaction {
        RehearsalSessions.update({ RehearsalSessions.id eq sessionId }) {
            if ("date" in fields) it[RehearsalSessions.date] = fields["date"]?.jsonPrimitive?.contentOrNull
            if ("eventType" in fields) it[RehearsalSessions.eventType] = fields["eventType"]?.jsonPrimitive?.contentOrNull
            if ("timeFrom" in fields) it[RehearsalSessions.timeFrom] = fields["timeFrom"]?.jsonPrimitive?.contentOrNull
            if ("timeTo" in fields) it[RehearsalSessions.timeTo] = fields["timeTo"]?.jsonPrimitive?.contentOrNull
            if ("venue" in fields) it[RehearsalSessions.venue] = fields["venue"]?.jsonPrimitive?.contentOrNull
        } > 0
    }

    fun deleteSession(sessionId: UUID): Boolean = transaction {
        RehearsalSessions.deleteWhere { RehearsalSessions.id eq sessionId } > 0
    }

    fun reorderSessions(planId: UUID, sessionIds: List<UUID>): Boolean = transaction {
        sessionIds.forEachIndexed { index, id ->
            RehearsalSessions.update({ (RehearsalSessions.id eq id) and (RehearsalSessions.planId eq planId) }) {
                it[sortOrder] = index
            }
        }
        true
    }

    // --- Focus Items ---

    fun createFocusItem(sessionId: UUID): FocusItemDTO = transaction {
        val nextOrder = SessionFocusItems.selectAll()
            .where { SessionFocusItems.sessionId eq sessionId }
            .count().toInt()

        val id = SessionFocusItems.insert {
            it[SessionFocusItems.sessionId] = sessionId
            it[sortOrder] = nextOrder
        } get SessionFocusItems.id

        FocusItemDTO(id, sessionId, nextOrder, null, null, null)
    }

    fun updateFocusItem(itemId: UUID, songId: UUID?, comment: String?): Boolean = transaction {
        SessionFocusItems.update({ SessionFocusItems.id eq itemId }) {
            it[SessionFocusItems.songId] = songId
            it[SessionFocusItems.comment] = comment
        } > 0
    }

    fun deleteFocusItem(itemId: UUID): Boolean = transaction {
        SessionFocusItems.deleteWhere { SessionFocusItems.id eq itemId } > 0
    }

    fun reorderFocusItems(sessionId: UUID, itemIds: List<UUID>): Boolean = transaction {
        itemIds.forEachIndexed { index, id ->
            SessionFocusItems.update({ (SessionFocusItems.id eq id) and (SessionFocusItems.sessionId eq sessionId) }) {
                it[sortOrder] = index
            }
        }
        true
    }
}
