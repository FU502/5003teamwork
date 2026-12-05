package com.example._003.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example._003.entity.DispatchRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface DispatchRecordRepository extends JpaRepository<DispatchRecord, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from DispatchRecord e where e.id = :id")
    Optional<DispatchRecord> findByIdForUpdate(@Param("id") Long id);


    Optional<DispatchRecord> findFirstByRiderIdAndStatusNotOrderByCreatedAtDesc(Long riderId, String status);
}