-- Add chorists_archived permission to all existing Admin groups
INSERT INTO group_permissions (group_id, feature, can_view, can_edit, can_delete)
SELECT pg.id, 'chorists_archived', TRUE, TRUE, TRUE
FROM permission_groups pg
WHERE pg.name = 'Admin'
ON CONFLICT (group_id, feature) DO NOTHING;
