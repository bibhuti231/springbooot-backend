package org.example.util;

import java.util.Set;

/** Tables owned by the application or by Flyway; users can neither see nor create them. */
public final class SystemTables {

    public static final Set<String> NAMES = Set.of("_table_metadata", "_schema_metadata", "flyway_schema_history");

    private SystemTables() {
    }

    public static boolean isHidden(String table) {
        return NAMES.contains(table) || table.startsWith("pg_") || table.startsWith("sql_");
    }
}
