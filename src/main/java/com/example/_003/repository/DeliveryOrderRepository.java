package com.example._003.repository;

import com.example._003.entity.DeliveryOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
@Repository
public interface DeliveryOrderRepository extends JpaRepository<DeliveryOrder, Long> {
    List<DeliveryOrder> findByStatus(String status);

    @Query("SELECT o FROM DeliveryOrder o " +
            "WHERE o.status = 'PENDING' " +               // 1. 必须是待接单状态
            "AND o.currentPosition = :riderPos " +        // 2. 订单始发地 == 骑手所在地
            "AND o.nextPosition = :destPos")              // 3. 订单下一站 == 目的地
    List<DeliveryOrder> findAvailableOrdersForRider(
            @Param("riderPos") Long riderPos,
            @Param("destPos") Long destPos);
}
