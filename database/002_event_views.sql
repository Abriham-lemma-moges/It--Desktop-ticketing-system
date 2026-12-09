USE ticketing_system;

CREATE OR REPLACE SQL SECURITY INVOKER VIEW ticket_assignments AS
SELECT id, ticket_id, actor_id, detail, created_at FROM ticket_events WHERE kind = 'ASSIGNED';

CREATE OR REPLACE SQL SECURITY INVOKER VIEW ticket_comments AS
SELECT id, ticket_id, actor_id, kind, detail, created_at
FROM ticket_events WHERE kind IN ('COMMENT', 'RESOLUTION');

CREATE OR REPLACE SQL SECURITY INVOKER VIEW ticket_status_history AS
SELECT id, ticket_id, actor_id, detail, created_at FROM ticket_events WHERE kind = 'STATUS';
