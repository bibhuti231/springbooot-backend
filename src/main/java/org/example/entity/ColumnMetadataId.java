package org.example.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class ColumnMetadataId implements Serializable {

    @Column(name = "table_name", length = 63)
    private String tableName;

    @Column(name = "column_name", length = 63)
    private String columnName;

    protected ColumnMetadataId() {
    }

    public ColumnMetadataId(String tableName, String columnName) {
        this.tableName = tableName;
        this.columnName = columnName;
    }

    public String getTableName() {
        return tableName;
    }

    public String getColumnName() {
        return columnName;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ColumnMetadataId other)) return false;
        return Objects.equals(tableName, other.tableName) && Objects.equals(columnName, other.columnName);
    }

    @Override
    public int hashCode() {
        return Objects.hash(tableName, columnName);
    }
}
