package org.example.controller;

import org.example.dto.*;
import org.example.service.SchemaService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api")
public class TableController {
    private final SchemaService schema;
    @Value("${server.port}")
    private int serverPort;
    public TableController(SchemaService schema) { this.schema = schema; }

    @GetMapping("/health")
    public Map<String,Object> health() { return Map.of("status","UP","service","Spring Boot Postgres DataHub","port",serverPort); }

    @PostMapping("/tables")
    public ResponseEntity<ApiResponse> create(@RequestBody TableCreationRequest request) {
        schema.createTable(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(new ApiResponse(true,"Table '"+request.tableName()+"' created successfully in PostgreSQL"));
    }

    @GetMapping("/tables")
    public List<TableSummaryResponse> list() { return schema.listTables(); }

    @GetMapping("/tables/{tableName}")
    public TableSummaryResponse get(@PathVariable String tableName) { return schema.getTable(tableName); }

    @PostMapping("/tables/{tableName}/columns")
    public ApiResponse addColumn(@PathVariable String tableName, @RequestBody AddFieldRequest request) {
        schema.addField(tableName, request);
        return new ApiResponse(true,"Field '"+request.name()+"' added to table '"+tableName+"'");
    }
}

@RestControllerAdvice
class ApiExceptionHandler {
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResponse> badRequest(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(new ApiResponse(false,e.getMessage()));
    }
    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<ApiResponse> notFound(NoSuchElementException e) {
        return ResponseEntity.status(404).body(new ApiResponse(false,e.getMessage()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse> invalidBody(HttpMessageNotReadableException e) {
        return ResponseEntity.badRequest().body(new ApiResponse(false,"Invalid or malformed JSON request body"));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponse> dataConflict(DataIntegrityViolationException e) {
        return ResponseEntity.status(409).body(new ApiResponse(false,"The operation conflicts with an existing value or database constraint"));
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ApiResponse> databaseError(DataAccessException e) {
        return ResponseEntity.status(500).body(new ApiResponse(false,"Database operation failed; verify the table, fields, values, and database connection"));
    }
}
