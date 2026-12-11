package org.example.dto;

import java.util.List;

public record AddFieldRequest(String name, String fieldType, String type, boolean primaryKey,
                              boolean nullable, boolean unique, String defaultValue, List<String> options) {
    public ColumnDefinition asColumnDefinition() {
        return new ColumnDefinition(name, fieldType, type, primaryKey, nullable, unique, defaultValue, options);
    }
}
