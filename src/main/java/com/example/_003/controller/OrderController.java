package com.example._003.controller;

import com.example._003.entity.DeliveryOrder;
import com.example._003.entity.DispatchRecord;
import com.example._003.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
@CrossOrigin(origins = "http://localhost:5173")
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    public DeliveryOrder create(@RequestBody DeliveryOrder order) {
        return orderService.createOrder(order);
    }

    @PostMapping("/{id}/dispatch")
    public DispatchRecord dispatch(@PathVariable Long id, @RequestParam Long riderId) {
        return orderService.dispatch(id, riderId);
    }

    @PutMapping("/{id}/accept")
    public DeliveryOrder accept(@PathVariable Long id, @RequestParam Long riderId) {
        return orderService.accept(id, riderId);
    }

    @PutMapping("/{id}/pickup")
    public DeliveryOrder pickup(@PathVariable Long id) {
        return orderService.pickup(id);
    }

    @PutMapping("/{id}/deliver")
    public DeliveryOrder deliver(@PathVariable Long id) {
        return orderService.deliver(id);
    }

    @GetMapping
    public List<DeliveryOrder> list() {
        return orderService.listAll();
    }

    @GetMapping("/{id}/dispatch-history")
    public List<DispatchRecord> history(@PathVariable Long id) {
        return orderService.dispatchHistory(id);
    }
}