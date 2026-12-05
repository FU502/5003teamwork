package com.example._003.controller;

import com.example._003.configure.OrderActor;
import com.example._003.configure.OrderActor.Role;
import com.example._003.entity.CourierTask;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
    public List<DeliveryOrder> pendingPickup(@AuthenticationPrincipal OrderActor actor, @PathVariable Long courierId) {
        return courierService.getPendingPickup(actor.requireOwner(Role.COURIER, courierId));
    }

    /** 待送货到家列表 */
    @GetMapping("/{courierId}/pending-delivery")
    public List<DeliveryOrder> pendingDelivery(@AuthenticationPrincipal OrderActor actor, @PathVariable Long courierId) {
        return courierService.getPendingDelivery(actor.requireOwner(Role.COURIER, courierId));
    }

    /** 接取件单 */
    @PostMapping("/{courierId}/take-pickup/{orderId}")
    public CourierTask takePickup(@AuthenticationPrincipal OrderActor actor, @PathVariable Long courierId,
                                  @PathVariable Long orderId) {
        return courierService.takePickup(actor.requireOwner(Role.COURIER, courierId), orderId);
    }

    /** 完成取件（送到站点） */
    @PutMapping("/task/{taskId}/complete-pickup")
    public String completePickup(@AuthenticationPrincipal OrderActor actor, @PathVariable Long taskId) {
        return courierService.completePickup(actor.require(Role.COURIER), taskId);
    }

    /** 接送货单 */
    @PostMapping("/{courierId}/take-delivery/{orderId}")
    public CourierTask takeDelivery(@AuthenticationPrincipal OrderActor actor, @PathVariable Long courierId,
                                    @PathVariable Long orderId) {
        return courierService.takeDelivery(actor.requireOwner(Role.COURIER, courierId), orderId);
    }

    /** 完成送货（到家） */
    @PutMapping("/task/{taskId}/complete-delivery")
    public String completeDelivery(@AuthenticationPrincipal OrderActor actor, @PathVariable Long taskId) {
        return courierService.completeDelivery(actor.require(Role.COURIER), taskId);
    }

    /** 我的进行中任务 */
    @GetMapping("/{courierId}/tasks")
    public List<CourierTask> myTasks(@AuthenticationPrincipal OrderActor actor, @PathVariable Long courierId) {
        return courierService.getMyTasks(actor.requireOwner(Role.COURIER, courierId));
    }
}