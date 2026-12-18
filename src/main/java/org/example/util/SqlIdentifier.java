package org.example.util;

import org.example.exception.BadRequestException;

import java.util.regex.Pattern;

/**
 * Table and column names are put into SQL text (they cannot be bind parameters),
 * so every name must pass this check before it reaches a query.
 */
public final class SqlIdentifier {

    /** Also used by @Pattern on request DTOs. */
    public static final String REGEX = "^[a-z0-9_]{1,63}$";
    public static final String INVALID_MESSAGE = "Invalid identifier; use 1-63 lowercase letters, digits, or underscores";

    private static final Pattern IDENTIFIER = Pattern.compile(REGEX);

    private SqlIdentifier() {
    }

    public static boolean isValid(String name) {
        return name != null && IDENTIFIER.matcher(name).matches();
    }

    public static String requireValid(String name) {
        if (!isValid(name)) {
            throw new BadRequestException(INVALID_MESSAGE);
        }
        return name;
    }

    /** Double-quotes an already validated identifier. */
    public static String quote(String name) {
        return "\"" + name + "\"";
    }

    /** public."table" for an already validated table name. */
    public static String qualifiedTable(String table) {
        return "public." + quote(table);
    }
}
