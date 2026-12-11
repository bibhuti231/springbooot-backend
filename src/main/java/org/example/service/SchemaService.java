package org.example.service;

import jakarta.annotation.PostConstruct;
import org.example.dto.AddFieldRequest;
import org.example.dto.ColumnDefinition;
import org.example.dto.TableCreationRequest;
import org.example.dto.TableSummaryResponse;
import org.example.repository.TableMetadataRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class SchemaService {
    private static final Pattern IDENTIFIER = Pattern.compile("^[a-z0-9_]{1,63}$");
    private static final Set<String> INTERNAL_TABLES = Set.of("_schema_metadata", "_table_metadata");
    private static final Pattern VARCHAR = Pattern.compile("VARCHAR\\(([1-9][0-9]{0,3})\\)");
    private static final Pattern NUMERIC = Pattern.compile("NUMERIC\\(([1-9][0-9]{0,3}),([0-9]{1,4})\\)");
    private static final Set<String> TYPES = Set.of("BIGSERIAL", "TEXT", "INTEGER", "BIGINT", "BOOLEAN", "TIMESTAMP", "TIMESTAMPTZ", "DATE", "UUID", "JSONB");
    private static final Set<String> FIELD_TYPES = Set.of("BIGSERIAL", "TEXT", "EMAIL", "URL", "CHECKBOX", "PICKLIST", "MULTI_PICKLIST", "NUMBER", "DATE", "DATETIME", "UUID", "JSON", "JSONB", "INTEGER", "BIGINT", "BOOLEAN", "TIMESTAMP", "TIMESTAMPTZ");
    private final JdbcTemplate jdbc;
    private final TableMetadataRepository metadata;

    public SchemaService(JdbcTemplate jdbc, TableMetadataRepository metadata) {
        this.jdbc = jdbc;
        this.metadata = metadata;
    }

    @PostConstruct
    public void initialize() { metadata.initialize(); }

    @Transactional
    public void createTable(TableCreationRequest request) {
        if (request == null || request.columns() == null || request.columns().isEmpty()) throw new IllegalArgumentException("At least one column is required");
        String table = identifier(request.tableName());
        if (INTERNAL_TABLES.contains(table)) throw new IllegalArgumentException("Reserved table name: " + table);
        List<String> definitions = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ColumnDefinition c : request.columns()) {
            validateField(c);
            if (!seen.add(c.name())) throw new IllegalArgumentException("Duplicate column: " + c.name());
            definitions.add(definition(c));
        }
        jdbc.execute("CREATE TABLE IF NOT EXISTS public.\"" + table + "\" (" + String.join(",", definitions) + ")");
        metadata.saveTable(table, request.description());
        request.columns().forEach(c -> metadata.saveColumn(table, c));
    }

    @Transactional
    public void addField(String rawTable, AddFieldRequest request) {
        String table = requireTable(rawTable);
        ColumnDefinition c = request == null ? null : request.asColumnDefinition();
        validateField(c);
        String ddl = "ALTER TABLE public.\"" + table + "\" ADD COLUMN \"" + c.name() + "\" " + normalizeType(c.type());
        if (c.primaryKey()) ddl += " PRIMARY KEY";
        else if (!c.nullable()) ddl += " NOT NULL";
        if (c.unique() && !c.primaryKey()) ddl += " UNIQUE";
        if (c.defaultValue() != null && !c.defaultValue().isBlank()) ddl += " DEFAULT " + allowedDefault(c.defaultValue(), c.type());
        jdbc.execute(ddl);
        metadata.saveColumn(table, c);
    }

    public List<TableSummaryResponse> listTables() {
        List<String> names = jdbc.queryForList("""
                SELECT table_name
                FROM information_schema.tables
                WHERE table_schema = 'public'
                  AND table_type = 'BASE TABLE'
                  AND table_name ~ '^[a-z0-9_]{1,63}$'
                  AND table_name NOT IN ('_schema_metadata', '_table_metadata')
                  AND table_name !~ '^(pg_|sql_)'
                ORDER BY table_name
                """, String.class);
        return names.stream().map(this::getTable).toList();
    }

    public TableSummaryResponse getTable(String rawTable) {
        String table = requireTable(rawTable);
        List<Map<String,Object>> row = jdbc.queryForList("SELECT t.table_name,m.description,m.created_at FROM information_schema.tables t LEFT JOIN public._table_metadata m ON m.table_name=t.table_name WHERE t.table_schema='public' AND t.table_name=? AND t.table_type='BASE TABLE'", table);
        if (row.isEmpty()) throw new NoSuchElementException("Table not found: " + table);
        List<ColumnDefinition> cols = jdbc.query("""
                SELECT c.column_name,
                  CASE WHEN c.data_type='character varying' THEN 'VARCHAR('||c.character_maximum_length||')'
                       WHEN c.data_type='numeric' THEN 'NUMERIC('||c.numeric_precision||','||c.numeric_scale||')'
                       WHEN c.data_type='timestamp with time zone' THEN 'TIMESTAMPTZ'
                       WHEN c.data_type='timestamp without time zone' THEN 'TIMESTAMP'
                       WHEN c.data_type='bigint' AND c.column_default LIKE 'nextval(%' THEN 'BIGSERIAL'
                       WHEN c.data_type='USER-DEFINED' THEN upper(c.udt_name) ELSE upper(c.data_type) END AS type,
                  c.is_nullable='YES' AS nullable, c.column_default,
                  EXISTS(SELECT 1 FROM information_schema.table_constraints tc JOIN information_schema.key_column_usage k
                    ON tc.constraint_name=k.constraint_name AND tc.table_schema=k.table_schema WHERE tc.table_schema=c.table_schema
                    AND tc.table_name=c.table_name AND tc.constraint_type='PRIMARY KEY' AND k.column_name=c.column_name) AS pk,
                  EXISTS(SELECT 1 FROM pg_index i JOIN pg_class t ON t.oid=i.indrelid JOIN pg_namespace n ON n.oid=t.relnamespace
                    JOIN pg_attribute a ON a.attrelid=t.oid AND a.attnum=ANY(i.indkey) WHERE n.nspname=c.table_schema
                    AND t.relname=c.table_name AND i.indisunique AND a.attname=c.column_name AND i.indnkeyatts=1) AS uq
                FROM information_schema.columns c WHERE c.table_schema='public' AND c.table_name=? ORDER BY c.ordinal_position
                """, (rs,n) -> metadata.enrich(table, new ColumnDefinition(rs.getString("column_name"), null, rs.getString("type"),
                rs.getBoolean("pk"), rs.getBoolean("nullable"), rs.getBoolean("uq"), rs.getString("column_default"), List.of())), table);
        Map<String,Object> r = row.get(0);
        Object created = r.get("created_at");
        return new TableSummaryResponse(table, (String)r.get("description"), cols.size(), toOffsetDateTime(created), "active", cols);
    }

    public String requireTable(String raw) {
        String table = identifier(raw);
        if (INTERNAL_TABLES.contains(table) || table.startsWith("pg_") || table.startsWith("sql_"))
            throw new NoSuchElementException("Table not found: " + table);
        Integer count = jdbc.queryForObject("SELECT count(*) FROM information_schema.tables WHERE table_schema='public' AND table_name=? AND table_type='BASE TABLE'", Integer.class, table);
        if (count == null || count == 0) throw new NoSuchElementException("Table not found: " + table);
        return table;
    }

    public static String identifier(String name) {
        if (name == null || !IDENTIFIER.matcher(name).matches()) throw new IllegalArgumentException("Invalid identifier; use 1-63 lowercase letters, digits, or underscores");
        return name;
    }

    private void validateField(ColumnDefinition c) {
        if (c == null) throw new IllegalArgumentException("Field is required");
        identifier(c.name());
        String type = normalizeType(c.type());
        String fieldType = c.fieldType() == null ? "" : c.fieldType().toUpperCase(Locale.ROOT);
        if (!FIELD_TYPES.contains(fieldType)) throw new IllegalArgumentException("Unsupported fieldType: " + fieldType);
        if (Set.of("PICKLIST", "MULTI_PICKLIST").contains(fieldType) && (c.options() == null || c.options().isEmpty())) throw new IllegalArgumentException(fieldType + " requires options");
        if (fieldType.equals("MULTI_PICKLIST") && !type.equals("JSONB")) throw new IllegalArgumentException("MULTI_PICKLIST fields must use JSONB");
        if (Set.of("EMAIL", "URL", "PICKLIST").contains(fieldType) && !type.startsWith("VARCHAR(") && !type.equals("TEXT")) throw new IllegalArgumentException(fieldType + " requires VARCHAR or TEXT");
        if (fieldType.equals("CHECKBOX") && !type.equals("BOOLEAN")) throw new IllegalArgumentException("CHECKBOX requires BOOLEAN");
        if (c.options() != null && c.options().size() > 500) throw new IllegalArgumentException("At most 500 options are allowed");
        if (c.options() != null && c.options().stream().anyMatch(o -> o == null || o.length() > 500)) throw new IllegalArgumentException("Options must be non-null and at most 500 characters");
    }

    private String definition(ColumnDefinition c) {
        String type = normalizeType(c.type());
        StringBuilder d = new StringBuilder("\"").append(c.name()).append("\" ").append(type);
        if (c.primaryKey()) d.append(" PRIMARY KEY"); else if (!c.nullable()) d.append(" NOT NULL");
        if (c.unique() && !c.primaryKey()) d.append(" UNIQUE");
        if (c.defaultValue() != null && !c.defaultValue().isBlank()) d.append(" DEFAULT ").append(allowedDefault(c.defaultValue(), type));
        return d.toString();
    }

    private String allowedDefault(String value, String type) {
        String v=value.trim().toLowerCase(Locale.ROOT);
        if (v.equals("false") && type.equals("BOOLEAN")) return "FALSE";
        if (v.equals("true") && type.equals("BOOLEAN")) return "TRUE";
        if (v.equals("now()") && Set.of("TIMESTAMP","TIMESTAMPTZ").contains(type)) return "NOW()";
        throw new IllegalArgumentException("Unsupported default value for type " + type);
    }

    private String normalizeType(String raw) {
        if (raw == null) throw new IllegalArgumentException("Column type is required");
        String type=raw.trim().toUpperCase(Locale.ROOT);
        if (TYPES.contains(type)) return type;
        Matcher v=VARCHAR.matcher(type); if (v.matches() && Integer.parseInt(v.group(1))<=10000) return type;
        Matcher n=NUMERIC.matcher(type); if (n.matches() && Integer.parseInt(n.group(1))<=1000 && Integer.parseInt(n.group(2))<=Integer.parseInt(n.group(1))) return type;
        throw new IllegalArgumentException("Unsupported column type: " + raw);
    }

    private java.time.OffsetDateTime toOffsetDateTime(Object value) {
        if (value == null) return null;
        if (value instanceof java.time.OffsetDateTime timestamp) return timestamp;
        if (value instanceof java.sql.Timestamp timestamp) return timestamp.toInstant().atOffset(java.time.ZoneOffset.UTC);
        if (value instanceof java.time.LocalDateTime timestamp) return timestamp.atOffset(java.time.ZoneOffset.UTC);
        if (value instanceof java.time.Instant instant) return instant.atOffset(java.time.ZoneOffset.UTC);
        if (value instanceof String text) {
            try { return java.time.OffsetDateTime.parse(text); }
            catch (java.time.format.DateTimeParseException ignored) {
                return java.time.LocalDateTime.parse(text.replace(' ', 'T')).atOffset(java.time.ZoneOffset.UTC);
            }
        }
        throw new IllegalStateException("Unsupported created_at value type: " + value.getClass().getName());
    }
}
