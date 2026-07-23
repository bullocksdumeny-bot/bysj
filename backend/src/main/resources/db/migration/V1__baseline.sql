-- Stage 1 baseline. Business tables will be introduced by their owning modules.
CREATE TABLE platform_schema_marker (
    id BIGINT NOT NULL PRIMARY KEY,
    description VARCHAR(128) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
);

INSERT INTO platform_schema_marker (id, description)
VALUES (1, 'stage-1-baseline');

