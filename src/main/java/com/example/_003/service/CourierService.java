package com.example._003.service;

import com.example._003.entity.*;
import com.example._003.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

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
        Courier courier = lockCourier(courierId);
        if ("BUSY".equalsIgnoreCase(courier.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "您当前忙碌，无法接新单");
        }
        DeliveryOrder order = lockOrder(orderId);

        if (!"WAITING_PICKUP_COURIER".equals(order.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "该订单当前不可取件");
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
    public String completePickup(long courierId, Long taskId) {
        Courier courier = lockCourier(courierId);
        CourierTask task = lockTask(courierId, taskId);
        if (!"DISPATCHED".equals(task.getStatus()) || !"PICKUP_FROM_HOME".equals(task.getTaskType())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "任务当前状态不允许完成");
        }

        DeliveryOrder order = lockOrder(task.getOrderId());
        if (!"PICKING_UP".equals(order.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "订单当前状态不允许完成任务");
        }

        task.setStatus("COMPLETED");
        task.setFinishTime(LocalDateTime.now());
        courierTaskRepo.save(task);

        // 释放快递员
        courier.setStatus("free");
        courierRepo.save(courier);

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
        Courier courier = lockCourier(courierId);
        if ("BUSY".equalsIgnoreCase(courier.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "您当前忙碌，无法接新单");
        }
        DeliveryOrder order = lockOrder(orderId);

        if (!"WAITING_DELIVERY_COURIER".equals(order.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "该订单当前不可配送");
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
    public String completeDelivery(long courierId, Long taskId) {
        Courier courier = lockCourier(courierId);
        CourierTask task = lockTask(courierId, taskId);
        if (!"DISPATCHED".equals(task.getStatus()) || !"DELIVER_TO_HOME".equals(task.getTaskType())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "任务当前状态不允许完成");
        }

        DeliveryOrder order = lockOrder(task.getOrderId());
        if (!"DELIVERING".equals(order.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "订单当前状态不允许完成任务");
        }

        task.setStatus("COMPLETED");
        task.setFinishTime(LocalDateTime.now());
        courierTaskRepo.save(task);

        courier.setStatus("free");
        courierRepo.save(courier);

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

    private Courier lockCourier(long id) {
        return courierRepo.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "快递员不存在"));
    }

    private DeliveryOrder lockOrder(long id) {
        return orderRepo.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "订单不存在"));
    }

    private CourierTask lockTask(long courierId, long taskId) {
        return courierTaskRepo.findByIdForUpdate(taskId)
                .filter(task -> Objects.equals(task.getCourierId(), courierId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "任务不存在"));
    }

    // 内部辅助：查站点名，注入 WarehouseRepository 会更好，这里简化
    private final WarehouseRepository warehouseRepository;

    private String findWarehouseName(Long warehouseId) {
        return warehouseRepository.findById(warehouseId)
                .map(Warehouse::getName).orElse("");
    }
}