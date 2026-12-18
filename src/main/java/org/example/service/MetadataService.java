package org.example.service;

import org.example.dto.ColumnDefinition;
import org.example.entity.ColumnMetadata;
import org.example.entity.ColumnMetadataId;
import org.example.entity.TableMetadata;
import org.example.repository.ColumnMetadataRepository;
import org.example.repository.TableMetadataRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Keeps _table_metadata and _schema_metadata in step with the user tables. */
@Service
public class MetadataService {

    private final TableMetadataRepository tableMetadataRepository;
    private final ColumnMetadataRepository columnMetadataRepository;

    public MetadataService(TableMetadataRepository tableMetadataRepository,
                           ColumnMetadataRepository columnMetadataRepository) {
        this.tableMetadataRepository = tableMetadataRepository;
        this.columnMetadataRepository = columnMetadataRepository;
    }

    /** Creates the table's metadata row, or updates its description if it already exists. */
    @Transactional
    public void saveTable(String table, String description) {
        TableMetadata metadata = tableMetadataRepository.findById(table).orElseGet(() -> new TableMetadata(table));
        metadata.setDescription(description);
        tableMetadataRepository.save(metadata);
    }

    /** Creates or updates the field type and options of one column. */
    @Transactional
    public void saveColumn(String table, ColumnDefinition column) {
        ColumnMetadataId id = new ColumnMetadataId(table, column.name());
        ColumnMetadata metadata = columnMetadataRepository.findById(id).orElseGet(() -> new ColumnMetadata(id));
        metadata.setFieldType(column.fieldType());
        metadata.setOptions(column.options());
        columnMetadataRepository.save(metadata);
    }

    @Transactional(readOnly = true)
    public Optional<TableMetadata> findTable(String table) {
        return tableMetadataRepository.findById(table);
    }

    /** Column name -> metadata, for every column of the table that has metadata. */
    @Transactional(readOnly = true)
    public Map<String, ColumnMetadata> findColumns(String table) {
        return columnMetadataRepository.findByIdTableName(table).stream()
                .collect(Collectors.toMap(ColumnMetadata::getColumnName, Function.identity()));
    }
}
