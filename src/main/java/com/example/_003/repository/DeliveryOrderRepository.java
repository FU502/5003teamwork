package com.example._003.repository;

import com.example._003.entity.DeliveryOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface DeliveryOrderRepository extends JpaRepository<DeliveryOrder, Long> {
    Optional<DeliveryOrder> findByOrderNo(String orderNo);
    List<DeliveryOrder> findByStatus(String status);
}
