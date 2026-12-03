package com.example._003.controller;

import com.example._003.configure.AccountPrincipal;
import com.example._003.dto.CreateOrderRequest;
import com.example._003.entity.DeliveryOrder;
import com.example._003.entity.DispatchRecord;
import com.example._003.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
@CrossOrigin(origins = "http://localhost:5173")
public class OrderController {

    private final OrderService orderService;

    //创建订单
    @PostMapping("/createOrder")
    public DeliveryOrder create(@RequestBody CreateOrderRequest order,
                                @AuthenticationPrincipal AccountPrincipal account) {
        requireOwnAccount(order.getUserId(), account);
        order.setUserId(account.id());
        return orderService.createOrder(order);
    }

    // 一次性接多个单
    @PostMapping("/dispatch-batch")
    public DispatchRecord dispatchBatch(@RequestParam(required = false) Long riderId,
                                        @RequestBody List<Long> orderIds,
                                        @AuthenticationPrincipal AccountPrincipal account) {
        requireOwnAccount(riderId, account);
        return orderService.dispatchBatch(account.id(), orderIds);
    }
    /**
     * 接口 1：骑手查看当前未完成的行程（用来展示订单列表）
     */
    @GetMapping("/rider/{riderId}/current-dispatch")
    public DispatchRecord getCurrentDispatch(@PathVariable Long riderId,
                                             @AuthenticationPrincipal AccountPrincipal account) {
        requireOwnAccount(riderId, account);
        return orderService.getCurrentDispatch(account.id());
    }

    /**
     * 接口 2：骑手确认送达（根据行程 ID）
     */
    @PutMapping("/dispatch/{dispatchId}/deliver")
    public String deliverByDispatchId(@PathVariable Long dispatchId,
                                      @AuthenticationPrincipal AccountPrincipal account) {
        return orderService.deliverByDispatchId(dispatchId, account.id());
    }

    private void requireOwnAccount(Long requestedId, AccountPrincipal account) {
        if (requestedId != null && requestedId != account.id()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无法操作其他账号的业务数据");
        }
    }

}