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
public class CourierService {

    private final CourierRepository courierRepo;
    private final CourierTaskRepository courierTaskRepo;
    private final DeliveryOrderRepository orderRepo;

    /**
     * 快递员查看待上门取件任务（状态=WAITING_PICKUP_COURIER，且起始站点是自己站点）
     */
    public List<DeliveryOrder> getPendingPickup(Long courierId) {
        Courier courier = courierRepo.findById(courierId)
                .orElseThrow(() -> new RuntimeException("快递员不存在"));
        return orderRepo.findByStatusAndPickupWarehouseId(
                "WAITING_PICKUP_COURIER", courier.getStationId());
    }

    /**
     * 快递员查看待送货到家任务（状态=WAITING_DELIVERY_COURIER，且目的站点是自己站点）
     */
    public List<DeliveryOrder> getPendingDelivery(Long courierId) {
        Courier courier = courierRepo.findById(courierId)
                .orElseThrow(() -> new RuntimeException("快递员不存在"));
        return orderRepo.findByStatusAndDeliveryWarehouseId(
                "WAITING_DELIVERY_COURIER", courier.getStationId());
    }

    /**
     * 接取件单：家 → 站点
     */
    @Transactional
    public CourierTask takePickup(Long courierId, Long orderId) {
        Courier courier = courierRepo.findById(courierId)
                .orElseThrow(() -> new RuntimeException("快递员不存在"));

        if ("BUSY".equals(courier.getStatus())) {
            throw new RuntimeException("您当前忙碌，无法接新单");
        }

        DeliveryOrder order = orderRepo.findById(orderId)
                .orElseThrow(() -> new RuntimeException("订单不存在"));

        if (!"WAITING_PICKUP_COURIER".equals(order.getStatus())) {
            throw new RuntimeException("该订单当前不可取件");
        }
        if (!courier.getStationId().equals(order.getPickupWarehouseId())) {
            throw new RuntimeException("该订单不在您所属站点的服务范围内");
        }

        // 订单状态推进
        order.setStatus("PICKING_UP");
        order.setUpdatedAt(LocalDateTime.now());
        orderRepo.save(order);

        // 快递员置忙
        courier.setStatus("BUSY");
        courierRepo.save(courier);

        // 生成取件任务
        CourierTask task = new CourierTask();
        task.setCourierId(courierId);
        task.setOrderId(orderId);
        task.setTaskType("PICKUP_FROM_HOME");
        task.setFromAddress(order.getPickupRealAddress());
        task.setToAddress(order.getPickupAddress());   // 最近站点名
        task.setStatus("DISPATCHED");
        task.setCreatedAt(LocalDateTime.now());
        return courierTaskRepo.save(task);
    }

    /**
     * 完成取件：件已送到起始站点，转入干线池
     */
    @Transactional
    public String completePickup(Long taskId) {
        CourierTask task = courierTaskRepo.findById(taskId)
                .orElseThrow(() -> new RuntimeException("任务不存在"));

        if ("COMPLETED".equals(task.getStatus())) {
            throw new RuntimeException("该任务已完成，请勿重复操作");
        }
        if (!"PICKUP_FROM_HOME".equals(task.getTaskType())) {
            throw new RuntimeException("任务类型错误");
        }

        task.setStatus("COMPLETED");
        task.setFinishTime(LocalDateTime.now());
        courierTaskRepo.save(task);

        // 释放快递员
        Courier courier = courierRepo.findById(task.getCourierId()).orElseThrow();
        courier.setStatus("free");
        courierRepo.save(courier);

        DeliveryOrder order = orderRepo.findById(task.getOrderId()).orElseThrow();
        order.setUpdatedAt(LocalDateTime.now());

        // 判断起终点是否同一站点：是则干线跳过，直接进入末端配送
        boolean sameStation = order.getPickupWarehouseId() != null
                && order.getPickupWarehouseId().equals(order.getDeliveryWarehouseId());

        // 路线只有一个节点（起终点同站）也视为直达
        String nfRoute = order.getNfRoute();
        boolean singleNodeRoute = nfRoute == null || !nfRoute.contains("-");

        if (sameStation || singleNodeRoute) {
            // 干线无需运输，直接到目的站点等送货
            order.setStatus("WAITING_DELIVERY_COURIER");
            order.setCurrentPosition(order.getDeliveryWarehouseId());
            order.setNextPosition(null);
            order.setNfRoute("");
        } else {
            // 进入干线池，等 Rider 接单
            order.setStatus("PENDING");
        }
        orderRepo.save(order);

        return "取件完成，订单已进入" + (sameStation || singleNodeRoute ? "末端配送" : "干线运输");
    }

    /**
     * 接送货单：站点 → 家
     */
    @Transactional
    public CourierTask takeDelivery(Long courierId, Long orderId) {
        Courier courier = courierRepo.findById(courierId)
                .orElseThrow(() -> new RuntimeException("快递员不存在"));

        if ("BUSY".equals(courier.getStatus())) {
            throw new RuntimeException("您当前忙碌，无法接新单");
        }

        DeliveryOrder order = orderRepo.findById(orderId)
                .orElseThrow(() -> new RuntimeException("订单不存在"));

        if (!"WAITING_DELIVERY_COURIER".equals(order.getStatus())) {
            throw new RuntimeException("该订单当前不可配送");
        }
        if (!courier.getStationId().equals(order.getDeliveryWarehouseId())) {
            throw new RuntimeException("该订单不在您所属站点的服务范围内");
        }

        order.setStatus("DELIVERING");
        order.setUpdatedAt(LocalDateTime.now());
        orderRepo.save(order);

        courier.setStatus("BUSY");
        courierRepo.save(courier);

        CourierTask task = new CourierTask();
        task.setCourierId(courierId);
        task.setOrderId(orderId);
        task.setTaskType("DELIVER_TO_HOME");
        task.setFromAddress(order.getDeliveryRealAddress() != null
                ? findWarehouseName(order.getDeliveryWarehouseId()) : "");
        task.setToAddress(order.getDeliveryRealAddress());
        task.setStatus("DISPATCHED");
        task.setCreatedAt(LocalDateTime.now());
        return courierTaskRepo.save(task);
    }

    /**
     * 完成送货：订单终态 DELIVERED
     */
    @Transactional
    public String completeDelivery(Long taskId) {
        CourierTask task = courierTaskRepo.findById(taskId)
                .orElseThrow(() -> new RuntimeException("任务不存在"));

        if ("COMPLETED".equals(task.getStatus())) {
            throw new RuntimeException("该任务已完成，请勿重复操作");
        }
        if (!"DELIVER_TO_HOME".equals(task.getTaskType())) {
            throw new RuntimeException("任务类型错误");
        }

        task.setStatus("COMPLETED");
        task.setFinishTime(LocalDateTime.now());
        courierTaskRepo.save(task);

        Courier courier = courierRepo.findById(task.getCourierId()).orElseThrow();
        courier.setStatus("free");
        courierRepo.save(courier);

        DeliveryOrder order = orderRepo.findById(task.getOrderId()).orElseThrow();
        order.setStatus("DELIVERED");
        order.setUpdatedAt(LocalDateTime.now());
        orderRepo.save(order);

        return "订单已送达";
    }

    /**
     * 快递员查看自己的任务列表（进行中）
     */
    public List<CourierTask> getMyTasks(Long courierId) {
        return courierTaskRepo.findByCourierIdAndStatus(courierId, "DISPATCHED");
    }

    // 内部辅助：查站点名，注入 WarehouseRepository 会更好，这里简化
    private final WarehouseRepository warehouseRepository;

    private String findWarehouseName(Long warehouseId) {
        return warehouseRepository.findById(warehouseId)
                .map(Warehouse::getName).orElse("");
    }
}