package org.example.dto.response;

import org.example.dto.ColumnDefinition;

import java.time.OffsetDateTime;
import java.util.List;

public record TableSummaryResponse(
        String tableName,
        String description,
        int columnCount,
        OffsetDateTime createdAt,
        String status,
        List<ColumnDefinition> columns) {
}
