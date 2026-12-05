package com.example._003.service;

import com.example._003.dto.OrderPage;
import com.example._003.entity.DeliveryOrder;
import com.example._003.entity.Rider;
import com.example._003.repository.DeliveryOrderRepository;
import com.example._003.repository.RiderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class ErrandOrderService {
    private final DeliveryOrderRepository orderRepo;
    private final RiderRepository riderRepo;

    @Transactional(readOnly = true)
    public OrderPage list(long riderId, String scope, int page, int pageSize) {
        var pageable = OrderPage.request(page, pageSize);
        return switch (scope) {
            case "available" -> OrderPage.from(orderRepo.findAvailableErrands(riderId, pageable));
            case "mine" -> OrderPage.from(orderRepo.findByBusinessTypeAndRiderId("1", riderId, pageable));
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "scope 必须是 available 或 mine");
        };
    }

    @Transactional
    public DeliveryOrder claim(long riderId, long orderId) {
        Rider rider = lockRider(riderId);
        DeliveryOrder order = lockErrand(orderId);
        requireStatus(order, "ERRAND_PENDING");
        if ("BUSY".equalsIgnoreCase(rider.getStatus())
                || (order.getRiderId() != null && order.getRiderId() != -1 && order.getRiderId() != riderId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "骑手忙碌或订单已分派");
        }
        rider.setStatus("BUSY");
        order.setRiderId(riderId);
        updateStatus(order, "ERRAND_ACCEPTED");
        return order;
    }

    @Transactional
    public DeliveryOrder pickup(long riderId, long orderId) {
        lockRider(riderId);
        DeliveryOrder order = lockOwnedErrand(riderId, orderId);
        requireStatus(order, "ERRAND_ACCEPTED");
        updateStatus(order, "ERRAND_IN_TRANSIT");
        return order;
    }

    @Transactional
    public DeliveryOrder deliver(long riderId, long orderId, String code) {
        Rider rider = lockRider(riderId);
        DeliveryOrder order = lockOwnedErrand(riderId, orderId);
        requireStatus(order, "ERRAND_IN_TRANSIT");
        String expected = order.getVerifyCode();
        if (code == null || !code.matches("[0-9]{4}") || expected == null
                || !MessageDigest.isEqual(code.getBytes(StandardCharsets.US_ASCII),
                                         expected.getBytes(StandardCharsets.US_ASCII))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "核销码错误");
        }
        updateStatus(order, "DELIVERED");
        rider.setStatus("free");
        return order;
    }

    private DeliveryOrder lockOwnedErrand(long riderId, long orderId) {
        DeliveryOrder order = lockErrand(orderId);
        if (!Objects.equals(order.getRiderId(), riderId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "订单不存在");
        }
        return order;
    }

    private DeliveryOrder lockErrand(long orderId) {
        return orderRepo.findByIdForUpdate(orderId).filter(order -> "1".equals(order.getBusinessType()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "订单不存在"));
    }

    private Rider lockRider(long riderId) {
        return riderRepo.findByIdForUpdate(riderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "骑手不存在"));
    }

    private void requireStatus(DeliveryOrder order, String status) {
        if (!status.equals(order.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "订单当前状态不允许该操作");
        }
    }

    private void updateStatus(DeliveryOrder order, String status) {
        order.setStatus(status);
        order.setUpdatedAt(LocalDateTime.now());
    }
}
