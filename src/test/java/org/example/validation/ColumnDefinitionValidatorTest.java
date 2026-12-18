package org.example.validation;

import org.example.dto.ColumnDefinition;
import org.example.exception.BadRequestException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ColumnDefinitionValidatorTest {

    private final ColumnDefinitionValidator validator = new ColumnDefinitionValidator();

    private static ColumnDefinition column(String fieldType, String type, String defaultValue, List<String> options) {
        return new ColumnDefinition("col", fieldType, type, false, true, false, defaultValue, options);
    }

    @Test
    void normalizesTypeFieldTypeAndDefault() {
        ColumnDefinition result = validator.validate(column("checkbox", "boolean", " False ", null));

        assertThat(result.type()).isEqualTo("BOOLEAN");
        assertThat(result.fieldType()).isEqualTo("CHECKBOX");
        assertThat(result.defaultValue()).isEqualTo("FALSE");
    }

    @Test
    void blankDefaultBecomesNull() {
        assertThat(validator.validate(column("TEXT", "TEXT", "  ", null)).defaultValue()).isNull();
    }

    @Test
    void acceptsVarcharAndNumericWithinLimits() {
        assertThat(validator.validate(column("TEXT", "varchar(255)", null, null)).type()).isEqualTo("VARCHAR(255)");
        assertThat(validator.validate(column("NUMBER", "NUMERIC(10,2)", null, null)).type()).isEqualTo("NUMERIC(10,2)");
    }

    @Test
    void rejectsUnknownOrOversizedTypes() {
        assertThatThrownBy(() -> validator.validate(column("TEXT", "MONEY", null, null)))
                .isInstanceOf(BadRequestException.class).hasMessage("Unsupported column type: MONEY");
        assertThatThrownBy(() -> validator.validate(column("TEXT", "VARCHAR(20000)", null, null)))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> validator.validate(column("NUMBER", "NUMERIC(5,6)", null, null)))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void rejectsUnsafeDefaults() {
        assertThatThrownBy(() -> validator.validate(column("TEXT", "TEXT", "'x'); DROP TABLE t; --", null)))
                .isInstanceOf(BadRequestException.class).hasMessage("Unsupported default value for type TEXT");
    }

    @Test
    void enforcesFieldTypeAndSqlTypeCombinations() {
        assertThatThrownBy(() -> validator.validate(column("CHECKBOX", "TEXT", null, null)))
                .hasMessage("CHECKBOX requires BOOLEAN");
        assertThatThrownBy(() -> validator.validate(column("MULTI_PICKLIST", "TEXT", null, List.of("a"))))
                .hasMessage("MULTI_PICKLIST fields must use JSONB");
        assertThatThrownBy(() -> validator.validate(column("EMAIL", "INTEGER", null, null)))
                .hasMessage("EMAIL requires VARCHAR or TEXT");
        assertThatThrownBy(() -> validator.validate(column("PICKLIST", "TEXT", null, List.of())))
                .hasMessage("PICKLIST requires options");
        assertThatThrownBy(() -> validator.validate(column("WHATEVER", "TEXT", null, null)))
                .hasMessage("Unsupported fieldType: WHATEVER");
    }

    @Test
    void rejectsInvalidColumnName() {
        ColumnDefinition bad = new ColumnDefinition("Bad Name", "TEXT", "TEXT", false, true, false, null, null);
        assertThatThrownBy(() -> validator.validate(bad)).isInstanceOf(BadRequestException.class);
    }
}
