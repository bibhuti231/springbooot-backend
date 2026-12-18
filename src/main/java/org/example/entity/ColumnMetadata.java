package org.example.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.ArrayList;
import java.util.List;

/** UI-level information about one column of a user table: field type and picklist options. */
@Entity
@Table(name = "_schema_metadata", schema = "public")
public class ColumnMetadata {

    @EmbeddedId
    private ColumnMetadataId id;

    @Column(name = "field_type", length = 40)
    private String fieldType;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "options", columnDefinition = "jsonb")
    private List<String> options = new ArrayList<>();

    @Column(name = "description")
    private String description;

    protected ColumnMetadata() {
    }

    public ColumnMetadata(ColumnMetadataId id) {
        this.id = id;
    }

    public ColumnMetadataId getId() {
        return id;
    }

    public String getColumnName() {
        return id.getColumnName();
    }

    public String getFieldType() {
        return fieldType;
    }

    public void setFieldType(String fieldType) {
        this.fieldType = fieldType;
    }

    public List<String> getOptions() {
        return options == null ? List.of() : options;
    }

    public void setOptions(List<String> options) {
        this.options = options == null ? new ArrayList<>() : new ArrayList<>(options);
    }

    public String getDescription() {
        return description;
    }
}
