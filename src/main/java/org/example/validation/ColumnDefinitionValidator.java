package org.example.validation;

import org.example.dto.ColumnDefinition;
import org.example.exception.BadRequestException;
import org.example.util.SqlIdentifier;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Validates a column coming from the client and returns it in normalized form:
 * upper-case SQL type and field type, and a default value that is safe to put in DDL.
 */
@Component
public class ColumnDefinitionValidator {

    private static final Pattern VARCHAR = Pattern.compile("VARCHAR\\(([1-9][0-9]{0,3})\\)");
    private static final Pattern NUMERIC = Pattern.compile("NUMERIC\\(([1-9][0-9]{0,3}),([0-9]{1,4})\\)");
    private static final int MAX_VARCHAR_LENGTH = 10000;
    private static final int MAX_NUMERIC_PRECISION = 1000;
    private static final int MAX_OPTIONS = 500;
    private static final int MAX_OPTION_LENGTH = 500;

    private static final Set<String> SQL_TYPES = Set.of(
            "BIGSERIAL", "TEXT", "INTEGER", "BIGINT", "BOOLEAN", "TIMESTAMP", "TIMESTAMPTZ", "DATE", "UUID", "JSONB");
    private static final Set<String> FIELD_TYPES = Set.of(
            "BIGSERIAL", "TEXT", "EMAIL", "URL", "CHECKBOX", "PICKLIST", "MULTI_PICKLIST", "NUMBER", "DATE",
            "DATETIME", "UUID", "JSON", "JSONB", "INTEGER", "BIGINT", "BOOLEAN", "TIMESTAMP", "TIMESTAMPTZ");

    public ColumnDefinition validate(ColumnDefinition column) {
        if (column == null) throw new BadRequestException("Field is required");
        SqlIdentifier.requireValid(column.name());

        String type = normalizeType(column.type());
        String fieldType = column.fieldType() == null ? "" : column.fieldType().toUpperCase(Locale.ROOT);
        validateFieldType(fieldType, type, column);

        return new ColumnDefinition(column.name(), fieldType, type, column.primaryKey(), column.nullable(),
                column.unique(), normalizeDefault(column.defaultValue(), type), column.options());
    }

    private void validateFieldType(String fieldType, String type, ColumnDefinition column) {
        if (!FIELD_TYPES.contains(fieldType)) {
            throw new BadRequestException("Unsupported fieldType: " + fieldType);
        }
        boolean picklist = fieldType.equals("PICKLIST") || fieldType.equals("MULTI_PICKLIST");
        if (picklist && (column.options() == null || column.options().isEmpty())) {
            throw new BadRequestException(fieldType + " requires options");
        }
        if (fieldType.equals("MULTI_PICKLIST") && !type.equals("JSONB")) {
            throw new BadRequestException("MULTI_PICKLIST fields must use JSONB");
        }
        if (Set.of("EMAIL", "URL", "PICKLIST").contains(fieldType) && !type.startsWith("VARCHAR(") && !type.equals("TEXT")) {
            throw new BadRequestException(fieldType + " requires VARCHAR or TEXT");
        }
        if (fieldType.equals("CHECKBOX") && !type.equals("BOOLEAN")) {
            throw new BadRequestException("CHECKBOX requires BOOLEAN");
        }
        if (column.options() != null) {
            if (column.options().size() > MAX_OPTIONS) {
                throw new BadRequestException("At most " + MAX_OPTIONS + " options are allowed");
            }
            if (column.options().stream().anyMatch(o -> o == null || o.length() > MAX_OPTION_LENGTH)) {
                throw new BadRequestException("Options must be non-null and at most " + MAX_OPTION_LENGTH + " characters");
            }
        }
    }

    private String normalizeType(String raw) {
        if (raw == null) throw new BadRequestException("Column type is required");
        String type = raw.trim().toUpperCase(Locale.ROOT);
        if (SQL_TYPES.contains(type)) return type;

        Matcher varchar = VARCHAR.matcher(type);
        if (varchar.matches() && Integer.parseInt(varchar.group(1)) <= MAX_VARCHAR_LENGTH) return type;

        Matcher numeric = NUMERIC.matcher(type);
        if (numeric.matches()) {
            int precision = Integer.parseInt(numeric.group(1));
            int scale = Integer.parseInt(numeric.group(2));
            if (precision <= MAX_NUMERIC_PRECISION && scale <= precision) return type;
        }
        throw new BadRequestException("Unsupported column type: " + raw);
    }

    /** Only a small whitelist of defaults is allowed, because the value goes into DDL text. */
    private String normalizeDefault(String value, String type) {
        if (value == null || value.isBlank()) return null;
        String v = value.trim().toLowerCase(Locale.ROOT);
        if (type.equals("BOOLEAN") && v.equals("false")) return "FALSE";
        if (type.equals("BOOLEAN") && v.equals("true")) return "TRUE";
        if ((type.equals("TIMESTAMP") || type.equals("TIMESTAMPTZ")) && v.equals("now()")) return "NOW()";
        throw new BadRequestException("Unsupported default value for type " + type);
    }
}
