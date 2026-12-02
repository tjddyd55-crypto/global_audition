-- Production super-admin bootstrap: remembers the last applied rotation request so that
-- restarts never reset the administrator password. Only a SHA-256 digest is stored.
CREATE TABLE super_admin_bootstrap_state (
    id SMALLINT PRIMARY KEY CHECK (id = 1),
    rotation_id_sha256 TEXT,
    applied_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
