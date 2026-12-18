package org.example.service;

import org.example.dto.ColumnDefinition;
import org.example.dto.request.TableCreationRequest;
import org.example.dto.response.TableSummaryResponse;
import org.example.exception.BadRequestException;
import org.example.exception.ResourceNotFoundException;
import org.example.repository.SchemaRepository;
import org.example.validation.ColumnDefinitionValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SchemaServiceTest {

    @Mock
    private SchemaRepository schemaRepository;
    @Mock
    private MetadataService metadataService;

    private SchemaService service;

    @BeforeEach
    void setUp() {
        service = new SchemaService(schemaRepository, metadataService, new ColumnDefinitionValidator());
    }

    private static ColumnDefinition col(String name, String fieldType, String type) {
        return new ColumnDefinition(name, fieldType, type, false, true, false, null, null);
    }

    @Test
    @SuppressWarnings("unchecked")
    void createTableStoresNormalizedColumnsAndMetadata() {
        var request = new TableCreationRequest("books", "All books",
                List.of(col("id", "BIGSERIAL", "bigserial"), col("title", "text", "varchar(100)")));

        service.createTable(request);

        ArgumentCaptor<List<ColumnDefinition>> columns = ArgumentCaptor.forClass(List.class);
        verify(schemaRepository).createTable(eq("books"), columns.capture());
        assertThat(columns.getValue()).extracting(ColumnDefinition::type).containsExactly("BIGSERIAL", "VARCHAR(100)");
        assertThat(columns.getValue()).extracting(ColumnDefinition::fieldType).containsExactly("BIGSERIAL", "TEXT");
        verify(metadataService).saveTable("books", "All books");
        verify(metadataService, times(2)).saveColumn(eq("books"), any());
    }

    @Test
    void createTableRejectsDuplicateColumns() {
        var request = new TableCreationRequest("books", null, List.of(col("a", "TEXT", "TEXT"), col("a", "TEXT", "TEXT")));

        assertThatThrownBy(() -> service.createTable(request)).hasMessage("Duplicate column: a");
        verify(schemaRepository, never()).createTable(anyString(), any());
    }

    @Test
    void createTableRejectsSystemTableNames() {
        var request = new TableCreationRequest("flyway_schema_history", null, List.of(col("a", "TEXT", "TEXT")));

        assertThatThrownBy(() -> service.createTable(request))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Reserved table name: flyway_schema_history");
    }

    @Test
    void systemAndMissingTablesAreNotFound() {
        assertThatThrownBy(() -> service.requireExistingTable("_table_metadata")).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.requireExistingTable("pg_class")).isInstanceOf(ResourceNotFoundException.class);

        when(schemaRepository.tableExists("ghost")).thenReturn(false);
        assertThatThrownBy(() -> service.requireExistingTable("ghost")).hasMessage("Table not found: ghost");
    }

    @Test
    void getTableMergesCatalogColumnsWithMetadata() {
        when(schemaRepository.tableExists("books")).thenReturn(true);
        when(metadataService.findTable("books")).thenReturn(Optional.empty());
        when(metadataService.findColumns("books")).thenReturn(Map.of());
        when(schemaRepository.findColumns("books")).thenReturn(List.of(col("title", null, "TEXT")));

        TableSummaryResponse table = service.getTable("books");

        assertThat(table.tableName()).isEqualTo("books");
        assertThat(table.columnCount()).isEqualTo(1);
        assertThat(table.description()).isNull();
        assertThat(table.status()).isEqualTo("active");
    }
}
