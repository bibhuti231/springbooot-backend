package org.example.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.example.util.SqlIdentifier.qualifiedTable;
import static org.example.util.SqlIdentifier.quote;

/**
 * Row-level CRUD on user-created tables.
 * Callers must pass a table that exists and column names that are validated.
 */
@Repository
public class TableDataRepository {

    private static final String FIND_COLUMN_TYPES = """
            SELECT column_name, data_type
            FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = ?
            """;

    private final JdbcTemplate jdbc;

    public TableDataRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Column name -> PostgreSQL data_type (for example "jsonb", "timestamp with time zone"). */
    public Map<String, String> findColumnTypes(String table) {
        Map<String, String> types = new HashMap<>();
        jdbc.query(FIND_COLUMN_TYPES, rs -> {
            types.put(rs.getString("column_name"), rs.getString("data_type"));
        }, table);
        return types;
    }

    public List<Map<String, Object>> findLatest(String table, int limit) {
        return jdbc.queryForList("SELECT * FROM " + qualifiedTable(table) + " ORDER BY id DESC LIMIT ?", limit);
    }

    public Optional<Map<String, Object>> findById(String table, long id) {
        return jdbc.queryForList("SELECT * FROM " + qualifiedTable(table) + " WHERE id = ?", id)
                .stream().findFirst();
    }

    /** Inserts one row and returns it as stored (including generated id and defaults). */
    public Map<String, Object> insert(String table, Map<String, Object> values) {
        List<String> columns = values.keySet().stream().map(c -> quote(c)).toList();
        String placeholders = String.join(",", Collections.nCopies(values.size(), "?"));
        String sql = "INSERT INTO " + qualifiedTable(table)
                + " (" + String.join(",", columns) + ") VALUES (" + placeholders + ") RETURNING *";
        return jdbc.queryForMap(sql, values.values().toArray());
    }

    public int deleteById(String table, long id) {
        return jdbc.update("DELETE FROM " + qualifiedTable(table) + " WHERE id = ?", id);
    }
}
