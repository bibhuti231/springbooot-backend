package org.example.mapper;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.exception.BadRequestException;
import org.junit.jupiter.api.Test;
import org.postgresql.util.PGobject;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RecordValueMapperTest {

    private final RecordValueMapper mapper = new RecordValueMapper(new ObjectMapper());

    @Test
    void convertsRequestValuesToJdbcTypes() {
        assertThat(mapper.toJdbcValue("date", "2026-01-31")).isEqualTo(Date.valueOf("2026-01-31"));
        assertThat(mapper.toJdbcValue("timestamp without time zone", "2026-01-31T10:15:00"))
                .isEqualTo(Timestamp.valueOf("2026-01-31 10:15:00"));
        assertThat(mapper.toJdbcValue("timestamp with time zone", "2026-01-31T10:15:00Z"))
                .isEqualTo(OffsetDateTime.parse("2026-01-31T10:15:00Z"));
        UUID id = UUID.randomUUID();
        assertThat(mapper.toJdbcValue("uuid", id.toString())).isEqualTo(id);
        assertThat(mapper.toJdbcValue("text", "plain")).isEqualTo("plain");
        assertThat(mapper.toJdbcValue("text", null)).isNull();
    }

    @Test
    void wrapsJsonValuesInPgObject() {
        Object value = mapper.toJdbcValue("jsonb", List.of("a", "b"));

        assertThat(value).isInstanceOf(PGobject.class);
        assertThat(((PGobject) value).getType()).isEqualTo("jsonb");
        assertThat(((PGobject) value).getValue()).isEqualTo("[\"a\",\"b\"]");
    }

    @Test
    void rejectsValuesThatDoNotMatchTheColumnType() {
        assertThatThrownBy(() -> mapper.toJdbcValue("date", "not-a-date"))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Invalid value for PostgreSQL type date");
    }

    @Test
    void turnsJsonColumnsBackIntoPlainValues() throws Exception {
        PGobject json = new PGobject();
        json.setType("jsonb");
        json.setValue("[\"x\"]");
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", 1L);
        row.put("tags", json);

        assertThat(mapper.toResponse(row)).containsEntry("id", 1L).containsEntry("tags", List.of("x"));
    }
}
