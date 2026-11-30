package model

import org.jetbrains.exposed.sql.Table

object RehearsalPlans : Table("rehearsal_plans") {
    val id = uuid("id").autoGenerate()
    val choirId = uuid("choir_id").references(Choirs.id)
    val name = varchar("name", 255)
    val createdAt = varchar("created_at", 50)

    override val primaryKey = PrimaryKey(id)
}

object RehearsalSessions : Table("rehearsal_sessions") {
    val id = uuid("id").autoGenerate()
    val planId = uuid("plan_id").references(RehearsalPlans.id)
    val sortOrder = integer("sort_order")
    val date = varchar("date", 10).nullable()
    val eventType = varchar("event_type", 100).nullable()
    val timeFrom = varchar("time_from", 5).nullable()
    val timeTo = varchar("time_to", 5).nullable()
    val venue = text("venue").nullable()

    override val primaryKey = PrimaryKey(id)
}

object SessionFocusItems : Table("session_focus_items") {
    val id = uuid("id").autoGenerate()
    val sessionId = uuid("session_id").references(RehearsalSessions.id)
    val sortOrder = integer("sort_order")
    val songId = uuid("song_id").references(Songs.id).nullable()
    val comment = text("comment").nullable()

    override val primaryKey = PrimaryKey(id)
}
