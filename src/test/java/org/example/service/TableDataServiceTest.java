package org.example.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.exception.BadRequestException;
import org.example.exception.ResourceNotFoundException;
import org.example.mapper.RecordValueMapper;
import org.example.repository.TableDataRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.Date;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TableDataServiceTest {

    @Mock
    private SchemaService schemaService;
    @Mock
    private TableDataRepository dataRepository;

    private TableDataService service;

    @BeforeEach
    void setUp() {
        service = new TableDataService(schemaService, dataRepository, new RecordValueMapper(new ObjectMapper()));
        when(schemaService.requireExistingTable("books")).thenReturn("books");
    }

    @Test
    @SuppressWarnings("unchecked")
    void createRecordConvertsValuesByColumnType() {
        when(dataRepository.findColumnTypes("books")).thenReturn(Map.of("title", "text", "published", "date"));
        when(dataRepository.insert(eq("books"), anyMap())).thenReturn(Map.of("id", 1L));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", "Dune");
        body.put("published", "1965-08-01");

        assertThat(service.createRecord("books", body)).containsEntry("id", 1L);

        ArgumentCaptor<Map<String, Object>> values = ArgumentCaptor.forClass(Map.class);
        verify(dataRepository).insert(eq("books"), values.capture());
        assertThat(values.getValue()).containsEntry("title", "Dune").containsEntry("published", Date.valueOf("1965-08-01"));
    }

    @Test
    void createRecordRejectsUnknownAndUnsafeColumns() {
        when(dataRepository.findColumnTypes("books")).thenReturn(Map.of("title", "text"));

        assertThatThrownBy(() -> service.createRecord("books", Map.of("nope", 1)))
                .isInstanceOf(BadRequestException.class).hasMessage("Unknown column: nope");
        assertThatThrownBy(() -> service.createRecord("books", Map.of("x\"; drop", 1)))
                .isInstanceOf(BadRequestException.class).hasMessage("Invalid column name");
        verify(dataRepository, never()).insert(anyString(), anyMap());
    }

    @Test
    void createRecordRejectsEmptyBody() {
        assertThatThrownBy(() -> service.createRecord("books", Map.of()))
                .hasMessage("Record body must contain fields");
    }

    @Test
    void deletingAMissingRecordIsNotFound() {
        when(dataRepository.deleteById("books", 9L)).thenReturn(0);

        assertThatThrownBy(() -> service.deleteRecord("books", 9L))
                .isInstanceOf(ResourceNotFoundException.class).hasMessage("Record not found");
    }
}
