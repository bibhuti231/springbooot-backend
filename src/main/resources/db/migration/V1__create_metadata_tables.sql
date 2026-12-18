-- Bookkeeping tables for user-created tables. IF NOT EXISTS keeps this safe
-- on databases that already had them before Flyway was introduced.

CREATE TABLE IF NOT EXISTS public._table_metadata (
    table_name  varchar(63) PRIMARY KEY,
    description text,
    created_at  timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public._schema_metadata (
    table_name  varchar(63) NOT NULL,
    column_name varchar(63) NOT NULL,
    field_type  varchar(40),
    options     jsonb,
    description text,
    PRIMARY KEY (table_name, column_name)
);
