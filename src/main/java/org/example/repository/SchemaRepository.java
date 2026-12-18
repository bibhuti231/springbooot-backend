package org.example.repository;

import org.example.dto.ColumnDefinition;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

import static org.example.util.SqlIdentifier.qualifiedTable;
import static org.example.util.SqlIdentifier.quote;

/**
 * DDL and catalog queries for user-created tables.
 * Callers must pass validated identifiers and validated column definitions.
 */
@Repository
public class SchemaRepository {

    private static final String COUNT_TABLE = """
            SELECT count(*) FROM information_schema.tables
            WHERE table_schema = 'public' AND table_name = ? AND table_type = 'BASE TABLE'
            """;
    private static final String FIND_USER_TABLE_NAMES = """
            SELECT table_name
            FROM information_schema.tables
            WHERE table_schema = 'public'
              AND table_type = 'BASE TABLE'
              AND table_name ~ '^[a-z0-9_]{1,63}$'
              AND table_name NOT IN ('_schema_metadata', '_table_metadata', 'flyway_schema_history')
              AND table_name !~ '^(pg_|sql_)'
            ORDER BY table_name
            """;
    private static final String FIND_COLUMNS = """
            SELECT c.column_name,
              CASE WHEN c.data_type = 'character varying' THEN 'VARCHAR(' || c.character_maximum_length || ')'
                   WHEN c.data_type = 'numeric' THEN 'NUMERIC(' || c.numeric_precision || ',' || c.numeric_scale || ')'
                   WHEN c.data_type = 'timestamp with time zone' THEN 'TIMESTAMPTZ'
                   WHEN c.data_type = 'timestamp without time zone' THEN 'TIMESTAMP'
                   WHEN c.data_type = 'bigint' AND c.column_default LIKE 'nextval(%' THEN 'BIGSERIAL'
                   WHEN c.data_type = 'USER-DEFINED' THEN upper(c.udt_name)
                   ELSE upper(c.data_type) END AS type,
              c.is_nullable = 'YES' AS nullable,
              c.column_default,
              EXISTS (SELECT 1 FROM information_schema.table_constraints tc
                      JOIN information_schema.key_column_usage k
                        ON tc.constraint_name = k.constraint_name AND tc.table_schema = k.table_schema
                      WHERE tc.table_schema = c.table_schema AND tc.table_name = c.table_name
                        AND tc.constraint_type = 'PRIMARY KEY' AND k.column_name = c.column_name) AS pk,
              EXISTS (SELECT 1 FROM pg_index i
                      JOIN pg_class t ON t.oid = i.indrelid
                      JOIN pg_namespace n ON n.oid = t.relnamespace
                      JOIN pg_attribute a ON a.attrelid = t.oid AND a.attnum = ANY(i.indkey)
                      WHERE n.nspname = c.table_schema AND t.relname = c.table_name
                        AND i.indisunique AND a.attname = c.column_name AND i.indnkeyatts = 1) AS uq
            FROM information_schema.columns c
            WHERE c.table_schema = 'public' AND c.table_name = ?
            ORDER BY c.ordinal_position
            """;

    private final JdbcTemplate jdbc;

    public SchemaRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public boolean tableExists(String table) {
        Integer count = jdbc.queryForObject(COUNT_TABLE, Integer.class, table);
        return count != null && count > 0;
    }

    public List<String> findUserTableNames() {
        return jdbc.queryForList(FIND_USER_TABLE_NAMES, String.class);
    }

    /** Columns as PostgreSQL sees them; fieldType and options come from metadata, not from here. */
    public List<ColumnDefinition> findColumns(String table) {
        return jdbc.query(FIND_COLUMNS, (rs, n) -> new ColumnDefinition(
                rs.getString("column_name"), null, rs.getString("type"),
                rs.getBoolean("pk"), rs.getBoolean("nullable"), rs.getBoolean("uq"),
                rs.getString("column_default"), List.of()), table);
    }

    public void createTable(String table, List<ColumnDefinition> columns) {
        List<String> definitions = columns.stream().map(this::columnSql).toList();
        jdbc.execute("CREATE TABLE IF NOT EXISTS " + qualifiedTable(table) + " (" + String.join(",", definitions) + ")");
    }

    public void addColumn(String table, ColumnDefinition column) {
        jdbc.execute("ALTER TABLE " + qualifiedTable(table) + " ADD COLUMN " + columnSql(column));
    }

    /** "name" TYPE [PRIMARY KEY | NOT NULL] [UNIQUE] [DEFAULT x] */
    private String columnSql(ColumnDefinition c) {
        StringBuilder sql = new StringBuilder(quote(c.name())).append(' ').append(c.type());
        if (c.primaryKey()) sql.append(" PRIMARY KEY");
        else if (!c.nullable()) sql.append(" NOT NULL");
        if (c.unique() && !c.primaryKey()) sql.append(" UNIQUE");
        if (c.defaultValue() != null) sql.append(" DEFAULT ").append(c.defaultValue());
        return sql.toString();
    }

}
