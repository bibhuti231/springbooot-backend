package org.example.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.example.dto.ColumnDefinition;
import org.example.util.SqlIdentifier;

import java.util.List;

public record AddFieldRequest(
        @NotBlank(message = "Column name is required")
        @Pattern(regexp = SqlIdentifier.REGEX, message = SqlIdentifier.INVALID_MESSAGE)
        String name,

        @NotBlank(message = "fieldType is required")
        String fieldType,

        @NotBlank(message = "Column type is required")
        String type,

        boolean primaryKey,
        boolean nullable,
        boolean unique,
        String defaultValue,

        @Size(max = 500, message = "At most 500 options are allowed")
        List<@NotNull(message = "Options must be non-null and at most 500 characters")
             @Size(max = 500, message = "Options must be non-null and at most 500 characters") String> options) {

    public ColumnDefinition toColumnDefinition() {
        return new ColumnDefinition(name, fieldType, type, primaryKey, nullable, unique, defaultValue, options);
    }
}
