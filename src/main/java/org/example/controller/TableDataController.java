package org.example.controller;

import org.example.dto.response.ApiResponse;
import org.example.service.TableDataService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/tables/{tableName}/data")
public class TableDataController {

    private final TableDataService dataService;

    public TableDataController(TableDataService dataService) {
        this.dataService = dataService;
    }

    @GetMapping
    public List<Map<String, Object>> listRecords(@PathVariable String tableName) {
        return dataService.listRecords(tableName);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> createRecord(@PathVariable String tableName, @RequestBody Map<String, Object> body) {
        return dataService.createRecord(tableName, body);
    }

    @GetMapping("/{recordId}")
    public Map<String, Object> getRecord(@PathVariable String tableName, @PathVariable long recordId) {
        return dataService.getRecord(tableName, recordId);
    }

    @DeleteMapping("/{recordId}")
    public ApiResponse deleteRecord(@PathVariable String tableName, @PathVariable long recordId) {
        dataService.deleteRecord(tableName, recordId);
        return ApiResponse.ok("Record deleted successfully");
    }
}
