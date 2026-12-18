package org.example.mapper;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.exception.BadRequestException;
import org.postgresql.util.PGobject;
import org.springframework.stereotype.Component;

import java.sql.Date;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Converts record values between JSON request/response shapes and JDBC/PostgreSQL types. */
@Component
public class RecordValueMapper {

    private final ObjectMapper objectMapper;

    public RecordValueMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /** Turns JSON/JSONB columns (PGobject) back into plain JSON values for the response. */
    public List<Map<String, Object>> toResponse(List<Map<String, Object>> rows) {
        return rows.stream().map(this::toResponse).toList();
    }

    public Map<String, Object> toResponse(Map<String, Object> row) {
        Map<String, Object> result = new LinkedHashMap<>();
        row.forEach((column, value) -> result.put(column, value instanceof PGobject pg ? parseJson(pg.getValue()) : value));
        return result;
    }

    /** Converts a request value to the Java type JDBC needs for the given PostgreSQL data_type. */
    public Object toJdbcValue(String dataType, Object value) {
        if (value == null) return null;
        try {
            return switch (dataType) {
                case "jsonb", "json" -> toJsonObject(dataType, value);
                case "uuid" -> value instanceof UUID ? value : UUID.fromString(value.toString());
                case "date" -> value instanceof Date ? value : Date.valueOf(value.toString());
                case "timestamp without time zone" ->
                        value instanceof Timestamp ? value : Timestamp.valueOf(value.toString().replace('T', ' '));
                case "timestamp with time zone" ->
                        value instanceof OffsetDateTime ? value : OffsetDateTime.parse(value.toString());
                default -> value;
            };
        } catch (Exception e) {
            throw new BadRequestException("Invalid value for PostgreSQL type " + dataType, e);
        }
    }

    private PGobject toJsonObject(String dataType, Object value) throws JsonProcessingException, SQLException {
        PGobject json = new PGobject();
        json.setType(dataType);
        json.setValue(value instanceof String s ? s : objectMapper.writeValueAsString(value));
        return json;
    }

    private Object parseJson(String json) {
        if (json == null) return null;
        try {
            return objectMapper.readValue(json, Object.class);
        } catch (JsonProcessingException e) {
            return json;
        }
    }
}
