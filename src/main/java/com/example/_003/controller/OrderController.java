package com.example._003.controller;

import com.example._003.configure.OrderActor;
import com.example._003.configure.OrderActor.Role;
import com.example._003.dto.CreateOrderRequest;
import com.example._003.dto.OrderPage;
import com.example._003.entity.DeliveryOrder;
import com.example._003.entity.DispatchRecord;
import com.example._003.service.ErrandOrderService;
import com.example._003.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class OrderController {
    private final OrderService orderService;
    private final ErrandOrderService errandService;

    @PostMapping("/createOrder")
    public DeliveryOrder create(@AuthenticationPrincipal OrderActor actor, @RequestBody CreateOrderRequest order) {
        return orderService.createOrder(actor.require(Role.USER), order);
    }

    @GetMapping
    public OrderPage list(@AuthenticationPrincipal OrderActor actor,
                          @RequestParam(defaultValue = "1") int page,
                          @RequestParam(defaultValue = "20") int pageSize) {
        return orderService.listUserOrders(actor.require(Role.USER), page, pageSize);
    }

    @GetMapping("/{orderId:[0-9]+}")
    public OrderDetail detail(@AuthenticationPrincipal OrderActor actor, @PathVariable long orderId) {
        DeliveryOrder order = orderService.getUserOrder(actor.require(Role.USER), orderId);
        return new OrderDetail(order, order.getVerifyCode());
    }

    @GetMapping("/rider/{riderId}/available")
    public List<DeliveryOrder> available(@AuthenticationPrincipal OrderActor actor,
                                         @PathVariable long riderId, @RequestParam String destWarehouseName) {
        return orderService.findMatchingOrders(actor.requireOwner(Role.RIDER, riderId), destWarehouseName);
    }

    @PostMapping("/dispatch-batch")
    public DispatchRecord dispatchBatch(@AuthenticationPrincipal OrderActor actor,
                                        @RequestParam long riderId, @RequestBody List<Long> orderIds) {
        return orderService.dispatchBatch(actor.requireOwner(Role.RIDER, riderId), orderIds);
    }

    @GetMapping("/rider/{riderId}/current-dispatch")
    public DispatchRecord getCurrentDispatch(@AuthenticationPrincipal OrderActor actor, @PathVariable long riderId) {
        return orderService.getCurrentDispatch(actor.requireOwner(Role.RIDER, riderId));
    }

    @PutMapping("/dispatch/{dispatchId}/deliver")
    public String deliverByDispatchId(@AuthenticationPrincipal OrderActor actor, @PathVariable long dispatchId) {
        return orderService.deliverByDispatchId(actor.require(Role.RIDER), dispatchId);
    }

    @GetMapping("/errands")
    public OrderPage errands(@AuthenticationPrincipal OrderActor actor,
                             @RequestParam(defaultValue = "available") String scope,
                             @RequestParam(defaultValue = "1") int page,
                             @RequestParam(defaultValue = "20") int pageSize) {
        return errandService.list(actor.require(Role.RIDER), scope, page, pageSize);
    }

    @PostMapping("/errands/{orderId}/claim")
    public DeliveryOrder claimErrand(@AuthenticationPrincipal OrderActor actor, @PathVariable long orderId) {
        return errandService.claim(actor.require(Role.RIDER), orderId);
    }

    @PutMapping("/errands/{orderId}/pickup")
    public DeliveryOrder pickupErrand(@AuthenticationPrincipal OrderActor actor, @PathVariable long orderId) {
        return errandService.pickup(actor.require(Role.RIDER), orderId);
    }

    @PutMapping("/errands/{orderId}/deliver")
    public DeliveryOrder deliverErrand(@AuthenticationPrincipal OrderActor actor,
                                       @PathVariable long orderId, @RequestBody VerifyRequest request) {
        return errandService.deliver(actor.require(Role.RIDER), orderId, request.verifyCode());
    }

    public record OrderDetail(DeliveryOrder order, String verifyCode) {}

    public record VerifyRequest(String verifyCode) {}
}
