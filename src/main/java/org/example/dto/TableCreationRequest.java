package org.example.dto;

import java.util.List;

public record TableCreationRequest(String tableName, String description, List<ColumnDefinition> columns) {
}
