package com.example._003.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

import com.example._003.entity.CourierTask;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CourierTaskRepository extends JpaRepository<CourierTask, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from CourierTask e where e.id = :id")
    Optional<CourierTask> findByIdForUpdate(@Param("id") Long id);

    List<CourierTask> findByCourierIdAndStatus(Long courierId, String status);
    List<CourierTask> findByOrderId(Long orderId);
}