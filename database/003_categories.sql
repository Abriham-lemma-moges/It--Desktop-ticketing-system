USE ticketing_system;

CREATE TABLE IF NOT EXISTS categories (
    name VARCHAR(80) PRIMARY KEY,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

INSERT IGNORE INTO categories (name)
SELECT DISTINCT category FROM tickets;
