package com.example._003.controller;

import com.example._003.entity.CourierTask;
import com.example._003.entity.DeliveryOrder;
import com.example._003.service.CourierService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/courier")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class CourierController {

    private final CourierService courierService;

    /** 待上门取件列表 */
    @GetMapping("/{courierId}/pending-pickup")
    public List<DeliveryOrder> pendingPickup(@PathVariable Long courierId) {
        return courierService.getPendingPickup(courierId);
    }

    /** 待送货到家列表 */
    @GetMapping("/{courierId}/pending-delivery")
    public List<DeliveryOrder> pendingDelivery(@PathVariable Long courierId) {
        return courierService.getPendingDelivery(courierId);
    }

    /** 接取件单 */
    @PostMapping("/{courierId}/take-pickup/{orderId}")
    public CourierTask takePickup(@PathVariable Long courierId,
                                  @PathVariable Long orderId) {
        return courierService.takePickup(courierId, orderId);
    }

    /** 完成取件（送到站点） */
    @PutMapping("/task/{taskId}/complete-pickup")
    public String completePickup(@PathVariable Long taskId) {
        return courierService.completePickup(taskId);
    }

    /** 接送货单 */
    @PostMapping("/{courierId}/take-delivery/{orderId}")
    public CourierTask takeDelivery(@PathVariable Long courierId,
                                    @PathVariable Long orderId) {
        return courierService.takeDelivery(courierId, orderId);
    }

    /** 完成送货（到家） */
    @PutMapping("/task/{taskId}/complete-delivery")
    public String completeDelivery(@PathVariable Long taskId) {
        return courierService.completeDelivery(taskId);
    }

    /** 我的进行中任务 */
    @GetMapping("/{courierId}/tasks")
    public List<CourierTask> myTasks(@PathVariable Long courierId) {
        return courierService.getMyTasks(courierId);
    }
}