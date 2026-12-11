package org.example.dto;

import java.util.List;

public record ColumnDefinition(String name, String fieldType, String type, boolean primaryKey,
                               boolean nullable, boolean unique, String defaultValue, List<String> options) {
}
