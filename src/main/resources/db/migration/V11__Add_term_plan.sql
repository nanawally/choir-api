CREATE TABLE rehearsal_plans (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    choir_id   UUID NOT NULL REFERENCES choirs(id),
    name       VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT now()
);

CREATE TABLE rehearsal_sessions (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    plan_id    UUID NOT NULL REFERENCES rehearsal_plans(id) ON DELETE CASCADE,
    sort_order INTEGER NOT NULL DEFAULT 0,
    date       DATE NULL,
    event_type VARCHAR(100) NULL,
    time_from  VARCHAR(5) NULL,
    time_to    VARCHAR(5) NULL,
    venue      TEXT NULL
);

CREATE TABLE session_focus_items (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id UUID NOT NULL REFERENCES rehearsal_sessions(id) ON DELETE CASCADE,
    sort_order INTEGER NOT NULL DEFAULT 0,
    song_id    UUID NULL REFERENCES songs(id) ON DELETE SET NULL,
    comment    TEXT NULL
);

CREATE INDEX idx_rehearsal_plans_choir_id ON rehearsal_plans(choir_id);
CREATE INDEX idx_rehearsal_sessions_plan_id ON rehearsal_sessions(plan_id);
CREATE INDEX idx_session_focus_items_session_id ON session_focus_items(session_id);
CREATE INDEX idx_session_focus_items_song_id ON session_focus_items(song_id);

-- Add term_plan permission to all existing Admin groups
INSERT INTO group_permissions (group_id, feature, can_view, can_edit, can_delete)
SELECT pg.id, 'term_plan', TRUE, TRUE, TRUE
FROM permission_groups pg
WHERE pg.name = 'Admin'
ON CONFLICT (group_id, feature) DO NOTHING;
