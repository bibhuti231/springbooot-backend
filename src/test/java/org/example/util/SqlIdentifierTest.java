package org.example.util;

import org.example.exception.BadRequestException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SqlIdentifierTest {

    @ParameterizedTest
    @ValueSource(strings = {"student", "a", "table_1", "_x"})
    void acceptsLowercaseIdentifiers(String name) {
        assertThat(SqlIdentifier.requireValid(name)).isEqualTo(name);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Student", "my table", "a-b", "x\"; DROP TABLE y; --"})
    void rejectsUnsafeIdentifiers(String name) {
        assertThat(SqlIdentifier.isValid(name)).isFalse();
        assertThatThrownBy(() -> SqlIdentifier.requireValid(name)).isInstanceOf(BadRequestException.class);
    }

    @Test
    void rejectsNullAndTooLong() {
        assertThat(SqlIdentifier.isValid(null)).isFalse();
        assertThat(SqlIdentifier.isValid("a".repeat(64))).isFalse();
        assertThat(SqlIdentifier.isValid("a".repeat(63))).isTrue();
    }

    @Test
    void quotesTableNames() {
        assertThat(SqlIdentifier.qualifiedTable("student")).isEqualTo("public.\"student\"");
    }
}
