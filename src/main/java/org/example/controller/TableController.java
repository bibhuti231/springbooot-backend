package org.example.controller;

import org.example.dto.request.AddFieldRequest;
import org.example.dto.request.TableCreationRequest;
import org.example.dto.response.ApiResponse;
import org.example.dto.response.TableSummaryResponse;
import jakarta.validation.Valid;
import org.example.service.SchemaService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/tables")
public class TableController {

    private final SchemaService schemaService;

    public TableController(SchemaService schemaService) {
        this.schemaService = schemaService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse createTable(@Valid @RequestBody TableCreationRequest request) {
        schemaService.createTable(request);
        return ApiResponse.ok("Table '" + request.tableName() + "' created successfully in PostgreSQL");
    }

    @GetMapping
    public List<TableSummaryResponse> listTables() {
        return schemaService.listTables();
    }

    @GetMapping("/{tableName}")
    public TableSummaryResponse getTable(@PathVariable String tableName) {
        return schemaService.getTable(tableName);
    }

    @PostMapping("/{tableName}/columns")
    public ApiResponse addField(@PathVariable String tableName, @Valid @RequestBody AddFieldRequest request) {
        schemaService.addField(tableName, request);
        return ApiResponse.ok("Field '" + request.name() + "' added to table '" + tableName + "'");
    }
}
