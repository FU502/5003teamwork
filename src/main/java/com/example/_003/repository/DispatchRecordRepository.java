package com.example._003.repository;

import com.example._003.entity.DispatchRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface DispatchRecordRepository extends JpaRepository<DispatchRecord, Long> {
    List<DispatchRecord> findByOrderIdOrderByCreatedAtDesc(Long orderId);
    Optional<DispatchRecord> findTopByOrderIdOrderByCreatedAtDesc(Long orderId);
}