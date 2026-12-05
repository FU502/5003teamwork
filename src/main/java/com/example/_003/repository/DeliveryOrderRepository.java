package com.example._003.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import java.util.Optional;

import com.example._003.entity.DeliveryOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Repository
public interface DeliveryOrderRepository extends JpaRepository<DeliveryOrder, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from DeliveryOrder e where e.id = :id")
    Optional<DeliveryOrder> findByIdForUpdate(@Param("id") Long id);

    Page<DeliveryOrder> findByUserId(Long userId, Pageable pageable);

    Optional<DeliveryOrder> findByIdAndUserId(Long id, Long userId);

    @Query("""
            select o from DeliveryOrder o
            where o.businessType = '1' and o.status = 'ERRAND_PENDING'
                and (o.riderId is null or o.riderId = -1 or o.riderId = :riderId)
            """)
    Page<DeliveryOrder> findAvailableErrands(@Param("riderId") Long riderId, Pageable pageable);

    Page<DeliveryOrder> findByBusinessTypeAndRiderId(String businessType, Long riderId, Pageable pageable);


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