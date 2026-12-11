package org.example.repository;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.dto.ColumnDefinition;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class TableMetadataRepository {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public TableMetadataRepository(JdbcTemplate jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    public void initialize() {
        jdbc.execute("CREATE TABLE IF NOT EXISTS public._table_metadata (table_name varchar(63) PRIMARY KEY, description text, created_at timestamptz NOT NULL DEFAULT now())");
        jdbc.execute("CREATE TABLE IF NOT EXISTS public._schema_metadata (table_name varchar(63) NOT NULL, column_name varchar(63) NOT NULL, field_type varchar(40), options jsonb, description text, PRIMARY KEY (table_name, column_name))");
    }

    public void saveTable(String table, String description) {
        jdbc.update("INSERT INTO public._table_metadata(table_name, description) VALUES (?, ?) ON CONFLICT(table_name) DO UPDATE SET description=EXCLUDED.description", table, description);
    }

    public void saveColumn(String table, ColumnDefinition column) {
        jdbc.update("INSERT INTO public._schema_metadata(table_name,column_name,field_type,options) VALUES (?,?,?,?::jsonb) ON CONFLICT(table_name,column_name) DO UPDATE SET field_type=EXCLUDED.field_type, options=EXCLUDED.options",
                table, column.name(), column.fieldType(), json(column.options()));
    }

    public ColumnDefinition enrich(String table, ColumnDefinition column) {
        List<ColumnDefinition> metadata = jdbc.query("SELECT field_type, options::text AS options FROM public._schema_metadata WHERE table_name=? AND column_name=?",
                (rs, n) -> new ColumnDefinition(column.name(), rs.getString("field_type"), column.type(), column.primaryKey(),
                        column.nullable(), column.unique(), column.defaultValue(), parseOptions(rs.getString("options"))), table, column.name());
        return metadata.isEmpty() ? column : metadata.get(0);
    }

    public String json(List<String> options) {
        try { return options == null ? "[]" : mapper.writeValueAsString(options); }
        catch (JsonProcessingException e) { throw new IllegalArgumentException("Invalid field options", e); }
    }

    private List<String> parseOptions(String json) {
        try { return json == null ? List.of() : mapper.readValue(json, new TypeReference<List<String>>() {}); }
        catch (JsonProcessingException e) { return List.of(); }
    }
}
