package org.example.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;

/** One row per user-created table: its description and creation time. */
@Entity
@Table(name = "_table_metadata", schema = "public")
public class TableMetadata {

    @Id
    @Column(name = "table_name", length = 63)
    private String tableName;

    @Column(name = "description")
    private String description;

    /** Filled by the database default now(). */
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected TableMetadata() {
    }

    public TableMetadata(String tableName) {
        this.tableName = tableName;
    }

    public String getTableName() {
        return tableName;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
