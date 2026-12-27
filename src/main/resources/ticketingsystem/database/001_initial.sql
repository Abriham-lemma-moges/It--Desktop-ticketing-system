CREATE TABLE users (
 id INTEGER PRIMARY KEY,
 username TEXT NOT NULL UNIQUE COLLATE NOCASE,
 full_name TEXT NOT NULL,
 email TEXT NOT NULL UNIQUE COLLATE NOCASE,
 password_hash TEXT NOT NULL,
 role TEXT NOT NULL DEFAULT 'USER' CHECK(role IN ('ADMIN','USER','TECHNICIAN')),
 active INTEGER NOT NULL DEFAULT 1 CHECK(active IN (0,1)),
 created_at INTEGER NOT NULL DEFAULT (unixepoch('subsec')*1000)
);
CREATE TABLE categories (
 name TEXT PRIMARY KEY NOT NULL COLLATE NOCASE,
 ticket_type TEXT NOT NULL CHECK(ticket_type IN ('HARDWARE','SOFTWARE','NETWORK')),
 active INTEGER NOT NULL DEFAULT 1 CHECK(active IN (0,1))
);
INSERT INTO categories(name,ticket_type) VALUES ('Hardware','HARDWARE'),('Software','SOFTWARE'),('Network','NETWORK');
CREATE TABLE tickets (
 id INTEGER PRIMARY KEY,
 requester_id INTEGER NOT NULL REFERENCES users(id),
 assignee_id INTEGER REFERENCES users(id),
 title TEXT NOT NULL CHECK(length(title) BETWEEN 3 AND 160),
 description TEXT NOT NULL CHECK(length(description) BETWEEN 5 AND 8000),
 category TEXT NOT NULL REFERENCES categories(name),
 priority TEXT NOT NULL CHECK(priority IN ('LOW','MEDIUM','HIGH','CRITICAL')),
 status TEXT NOT NULL DEFAULT 'OPEN' CHECK(status IN ('OPEN','ASSIGNED','IN_PROGRESS','RESOLVED','CLOSED')),
 created_at INTEGER NOT NULL DEFAULT (unixepoch('subsec')*1000),
 updated_at INTEGER NOT NULL DEFAULT (unixepoch('subsec')*1000),
 resolved_at INTEGER,
 closed_at INTEGER,
 version INTEGER NOT NULL DEFAULT 0,
 CHECK((status='OPEN')=(assignee_id IS NULL)),
 CHECK((status IN ('RESOLVED','CLOSED'))=(resolved_at IS NOT NULL)),
 CHECK((status='CLOSED')=(closed_at IS NOT NULL))
);
CREATE TABLE ticket_events (
 id INTEGER PRIMARY KEY,
 ticket_id INTEGER NOT NULL REFERENCES tickets(id),
 actor_id INTEGER NOT NULL REFERENCES users(id),
 kind TEXT NOT NULL CHECK(kind IN ('CREATED','EDITED','ASSIGNED','STATUS','COMMENT','RESOLUTION')),
 detail TEXT NOT NULL,
 old_status TEXT,
 new_status TEXT,
 old_assignee_id INTEGER REFERENCES users(id),
 new_assignee_id INTEGER REFERENCES users(id),
 created_at INTEGER NOT NULL DEFAULT (unixepoch('subsec')*1000)
);
CREATE INDEX ix_requester ON tickets(requester_id,created_at);
CREATE INDEX ix_assignee ON tickets(assignee_id,status,created_at);
CREATE INDEX ix_status ON tickets(status,created_at);
CREATE INDEX ix_events ON ticket_events(ticket_id,id);
CREATE VIEW ticket_assignments AS SELECT * FROM ticket_events WHERE kind='ASSIGNED';
CREATE VIEW ticket_comments AS SELECT * FROM ticket_events WHERE kind IN ('COMMENT','RESOLUTION');
CREATE VIEW ticket_status_history AS SELECT * FROM ticket_events WHERE kind='STATUS';
