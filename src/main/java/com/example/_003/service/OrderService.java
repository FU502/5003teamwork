package com.example._003.service;

import com.example._003.entity.*;
import com.example._003.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final DeliveryOrderRepository orderRepo;
    private final RiderRepository riderRepo;
    private final DispatchRecordRepository dispatchRepo;
    private final AppUserRepository userRepo;
    private final WarehouseRepository warehouseRepo;

    /** 创建订单 */
    @Transactional
    public DeliveryOrder createOrder(DeliveryOrder order) {
        if (!userRepo.existsById(order.getUserId())) {
            throw new RuntimeException("用户不存在");
        }
        order.setStatus("PENDING");
        order.setDispatchStatus("WAITING");
        order.setCreatedAt(LocalDateTime.now());
        order.setUpdatedAt(LocalDateTime.now());
        return orderRepo.save(order);
    }

    /** 调度匹配：同站点在线骑手 */
    @Transactional
    public DispatchRecord dispatch(Long orderId, Long riderId) {
        DeliveryOrder order = orderRepo.findById(orderId)
                .orElseThrow(() -> new RuntimeException("订单不存在"));
        if (!"PENDING".equals(order.getStatus())) {
            throw new RuntimeException("订单状态不可调度");
        }
        Rider rider = riderRepo.findById(riderId)
                .orElseThrow(() -> new RuntimeException("骑手不存在"));
        if (!"ONLINE".equals(rider.getStatus())) {
            throw new RuntimeException("骑手不在线");
        }

        order.setRiderId(riderId);
        order.setDispatchStatus("MATCHED");
        order.setMatchedAt(LocalDateTime.now());
        order.setUpdatedAt(LocalDateTime.now());
        orderRepo.save(order);

        Long start = rider.getPositionId();
        Long end = rider.getPositionId();

        DispatchRecord record = new DispatchRecord();
        record.setOrderId(orderId);
        record.setRiderId(riderId);
        record.setResult("MATCHED");
        record.setReason("同站点在线骑手匹配");
        record.setRoute(start + "-" + end);
        record.setNfRoute(start + "-" + end);
        record.setCurrentPosition(start);
        record.setNextPosition(end);
        record.setCreatedAt(LocalDateTime.now());
        return dispatchRepo.save(record);
    }

    /** 骑手接单 */
    @Transactional
    public DeliveryOrder accept(Long orderId, Long riderId) {
        DeliveryOrder order = orderRepo.findById(orderId)
                .orElseThrow(() -> new RuntimeException("订单不存在"));
        if (!"PENDING".equals(order.getStatus())) {
            throw new RuntimeException("订单当前状态不可接单");
        }
        if (!riderId.equals(order.getRiderId())) {
            throw new RuntimeException("该订单未分配给此骑手");
        }
        order.setStatus("ACCEPTED");
        order.setUpdatedAt(LocalDateTime.now());
        orderRepo.save(order);

        Rider rider = riderRepo.findById(riderId).orElseThrow();
        rider.setStatus("BUSY");
        riderRepo.save(rider);
        return order;
    }

    /** 取货出发 */
    @Transactional
    public DeliveryOrder pickup(Long orderId) {
        DeliveryOrder order = orderRepo.findById(orderId)
                .orElseThrow(() -> new RuntimeException("订单不存在"));
        if (!"ACCEPTED".equals(order.getStatus())) {
            throw new RuntimeException("订单未接单，不能取货");
        }
        order.setStatus("PICKED_UP");
        order.setUpdatedAt(LocalDateTime.now());
        orderRepo.save(order);

        dispatchRepo.findTopByOrderIdOrderByCreatedAtDesc(orderId).ifPresent(r -> {
            r.setCurrentPosition(r.getNextPosition());
            r.setNfRoute("");
            dispatchRepo.save(r);
        });
        return order;
    }

    /** 送达完成 */
    @Transactional
    public DeliveryOrder deliver(Long orderId) {
        DeliveryOrder order = orderRepo.findById(orderId)
                .orElseThrow(() -> new RuntimeException("订单不存在"));
        if (!"PICKED_UP".equals(order.getStatus())) {
            throw new RuntimeException("订单未取货，不能送达");
        }
        order.setStatus("DELIVERED");
        order.setUpdatedAt(LocalDateTime.now());
        orderRepo.save(order);

        dispatchRepo.findTopByOrderIdOrderByCreatedAtDesc(orderId).ifPresent(r -> {
            r.setFinishTime(LocalDateTime.now());
            r.setNfRoute("");
            dispatchRepo.save(r);
        });

        if (order.getRiderId() != null) {
            riderRepo.findById(order.getRiderId()).ifPresent(r -> {
                r.setStatus("ONLINE");
                riderRepo.save(r);
            });
        }
        return order;
    }

    public List<DeliveryOrder> listAll() {
        return orderRepo.findAll();
    }

    public List<DispatchRecord> dispatchHistory(Long orderId) {
        return dispatchRepo.findByOrderIdOrderByCreatedAtDesc(orderId);
    }
}