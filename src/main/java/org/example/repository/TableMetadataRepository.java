package org.example.repository;

import org.example.entity.TableMetadata;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface TableMetadataRepository extends JpaRepository<TableMetadata, String> {
}
