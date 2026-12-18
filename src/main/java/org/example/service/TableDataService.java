package org.example.service;

import org.example.exception.BadRequestException;
import org.example.exception.ResourceNotFoundException;
import org.example.mapper.RecordValueMapper;
import org.example.repository.TableDataRepository;
import org.example.util.SqlIdentifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Reading, inserting and deleting records in user tables. */
@Service
public class TableDataService {

    private static final int MAX_RECORDS = 100;

    private final SchemaService schemaService;
    private final TableDataRepository dataRepository;
    private final RecordValueMapper valueMapper;

    public TableDataService(SchemaService schemaService, TableDataRepository dataRepository, RecordValueMapper valueMapper) {
        this.schemaService = schemaService;
        this.dataRepository = dataRepository;
        this.valueMapper = valueMapper;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listRecords(String tableName) {
        String table = schemaService.requireExistingTable(tableName);
        return valueMapper.toResponse(dataRepository.findLatest(table, MAX_RECORDS));
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getRecord(String tableName, long recordId) {
        String table = schemaService.requireExistingTable(tableName);
        return dataRepository.findById(table, recordId)
                .map(valueMapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Record not found"));
    }

    @Transactional
    public Map<String, Object> createRecord(String tableName, Map<String, Object> body) {
        String table = schemaService.requireExistingTable(tableName);
        if (body == null || body.isEmpty()) throw new BadRequestException("Record body must contain fields");

        Map<String, String> columnTypes = dataRepository.findColumnTypes(table);
        Map<String, Object> values = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : body.entrySet()) {
            String column = entry.getKey();
            if (!SqlIdentifier.isValid(column)) throw new BadRequestException("Invalid column name");
            String dataType = columnTypes.get(column);
            if (dataType == null) throw new BadRequestException("Unknown column: " + column);
            values.put(column, valueMapper.toJdbcValue(dataType, entry.getValue()));
        }
        return valueMapper.toResponse(dataRepository.insert(table, values));
    }

    @Transactional
    public void deleteRecord(String tableName, long recordId) {
        String table = schemaService.requireExistingTable(tableName);
        if (dataRepository.deleteById(table, recordId) == 0) {
            throw new ResourceNotFoundException("Record not found");
        }
    }
}
