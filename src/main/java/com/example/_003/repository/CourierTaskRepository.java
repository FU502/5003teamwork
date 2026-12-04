package com.example._003.repository;

import com.example._003.entity.CourierTask;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CourierTaskRepository extends JpaRepository<CourierTask, Long> {
    List<CourierTask> findByCourierIdAndStatus(Long courierId, String status);
    List<CourierTask> findByOrderId(Long orderId);
}