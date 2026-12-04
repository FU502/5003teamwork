package com.example._003.repository;

import com.example._003.entity.DeliveryOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DeliveryOrderRepository extends JpaRepository<DeliveryOrder, Long> {

    List<DeliveryOrder> findByStatus(String status);

    // 末端取件：某站点待取件订单
    List<DeliveryOrder> findByStatusAndPickupWarehouseId(String status, Long pickupWarehouseId);

    // 末端送货：某站点待送货订单
    List<DeliveryOrder> findByStatusAndDeliveryWarehouseId(String status, Long deliveryWarehouseId);

    @Query("SELECT o FROM DeliveryOrder o " +
            "WHERE o.status = 'PENDING' " +
            "AND o.currentPosition = :riderPos " +
            "AND o.nextPosition = :destPos")
    List<DeliveryOrder> findAvailableOrdersForRider(
            @Param("riderPos") Long riderPos,
            @Param("destPos") Long destPos);
}