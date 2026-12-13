package com.example.performance.repository;

import com.example.performance.model.ParsedRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ParsedRecordRepository extends JpaRepository<ParsedRecord, Long> {
    List<ParsedRecord> findByStatus(String status);
    long countByStatus(String status);
}
