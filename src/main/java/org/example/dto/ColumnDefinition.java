package org.example.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.example.util.SqlIdentifier;

import java.util.List;

/**
 * One column: sent by the client when creating a table, and returned when describing one.
 * Annotations cover single-field rules; type combinations are checked by ColumnDefinitionValidator.
 */
public record ColumnDefinition(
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
}
