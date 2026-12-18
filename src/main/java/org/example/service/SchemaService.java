package org.example.service;

import org.example.dto.ColumnDefinition;
import org.example.dto.request.AddFieldRequest;
import org.example.dto.request.TableCreationRequest;
import org.example.dto.response.TableSummaryResponse;
import org.example.entity.ColumnMetadata;
import org.example.entity.TableMetadata;
import org.example.exception.BadRequestException;
import org.example.exception.ResourceNotFoundException;
import org.example.repository.SchemaRepository;
import org.example.util.SqlIdentifier;
import org.example.util.SystemTables;
import org.example.validation.ColumnDefinitionValidator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Creating, describing and altering user tables. */
@Service
public class SchemaService {

    private static final String ACTIVE_STATUS = "active";

    private final SchemaRepository schemaRepository;
    private final MetadataService metadataService;
    private final ColumnDefinitionValidator columnValidator;

    public SchemaService(SchemaRepository schemaRepository,
                         MetadataService metadataService,
                         ColumnDefinitionValidator columnValidator) {
        this.schemaRepository = schemaRepository;
        this.metadataService = metadataService;
        this.columnValidator = columnValidator;
    }

    @Transactional
    public void createTable(TableCreationRequest request) {
        if (request == null || request.columns() == null || request.columns().isEmpty()) {
            throw new BadRequestException("At least one column is required");
        }
        String table = SqlIdentifier.requireValid(request.tableName());
        if (SystemTables.NAMES.contains(table)) {
            throw new BadRequestException("Reserved table name: " + table);
        }

        List<ColumnDefinition> columns = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ColumnDefinition raw : request.columns()) {
            ColumnDefinition column = columnValidator.validate(raw);
            if (!seen.add(column.name())) throw new BadRequestException("Duplicate column: " + column.name());
            columns.add(column);
        }

        schemaRepository.createTable(table, columns);
        metadataService.saveTable(table, request.description());
        columns.forEach(column -> metadataService.saveColumn(table, column));
    }

    @Transactional
    public void addField(String tableName, AddFieldRequest request) {
        String table = requireExistingTable(tableName);
        if (request == null) throw new BadRequestException("Field is required");
        ColumnDefinition column = columnValidator.validate(request.toColumnDefinition());

        schemaRepository.addColumn(table, column);
        metadataService.saveColumn(table, column);
    }

    @Transactional(readOnly = true)
    public List<TableSummaryResponse> listTables() {
        return schemaRepository.findUserTableNames().stream().map(this::getTable).toList();
    }

    @Transactional(readOnly = true)
    public TableSummaryResponse getTable(String tableName) {
        String table = requireExistingTable(tableName);
        Optional<TableMetadata> tableMetadata = metadataService.findTable(table);

        Map<String, ColumnMetadata> columnMetadata = metadataService.findColumns(table);
        List<ColumnDefinition> columns = schemaRepository.findColumns(table).stream()
                .map(column -> withMetadata(column, columnMetadata.get(column.name())))
                .toList();

        return new TableSummaryResponse(
                table,
                tableMetadata.map(TableMetadata::getDescription).orElse(null),
                columns.size(),
                tableMetadata.map(TableMetadata::getCreatedAt).orElse(null),
                ACTIVE_STATUS,
                columns);
    }

    /** Validates the name and checks that it is an existing user table (not a system table). */
    public String requireExistingTable(String tableName) {
        String table = SqlIdentifier.requireValid(tableName);
        if (SystemTables.isHidden(table) || !schemaRepository.tableExists(table)) {
            throw new ResourceNotFoundException("Table not found: " + table);
        }
        return table;
    }

    private ColumnDefinition withMetadata(ColumnDefinition column, ColumnMetadata metadata) {
        if (metadata == null) return column;
        return new ColumnDefinition(column.name(), metadata.getFieldType(), column.type(), column.primaryKey(),
                column.nullable(), column.unique(), column.defaultValue(), metadata.getOptions());
    }
}
