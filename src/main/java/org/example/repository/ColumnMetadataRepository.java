package org.example.repository;

import org.example.entity.ColumnMetadata;
import org.example.entity.ColumnMetadataId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ColumnMetadataRepository extends JpaRepository<ColumnMetadata, ColumnMetadataId> {

    List<ColumnMetadata> findByIdTableName(String tableName);
}
