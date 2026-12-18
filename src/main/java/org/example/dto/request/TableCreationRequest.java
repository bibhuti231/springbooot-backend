package org.example.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.example.dto.ColumnDefinition;
import org.example.util.SqlIdentifier;

import java.util.List;

public record TableCreationRequest(
        @NotBlank(message = "Table name is required")
        @Pattern(regexp = SqlIdentifier.REGEX, message = SqlIdentifier.INVALID_MESSAGE)
        String tableName,

        String description,

        @NotEmpty(message = "At least one column is required")
        List<@NotNull(message = "Field is required") @Valid ColumnDefinition> columns) {
}
