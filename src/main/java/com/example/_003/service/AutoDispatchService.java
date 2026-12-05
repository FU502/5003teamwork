package com.example._003.service;

import com.example._003.config.DispatchProperties;
import com.example._003.dto.DispatchCandidate;
import com.example._003.dto.DispatchResult;
import com.example._003.entity.DeliveryOrder;
import com.example._003.entity.DispatchRecord;
import com.example._003.entity.Rider;
import com.example._003.repository.DeliveryOrderRepository;
import com.example._003.repository.DispatchRecordRepository;
import com.example._003.repository.RiderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AutoDispatchService {

    private final DeliveryOrderRepository orderRepository;
    private final RiderRepository riderRepository;
    private final DispatchRecordRepository dispatchRecordRepository;
    private final WarehouseGraphService warehouseGraphService;
    private final DispatchProperties props;

    /**
     * 单订单自动派单。
     * 物流单（business_type=0）：rider 当前仓库到订单起点仓库的 BFS 跳数 + 负载评分；
     * 跑腿单（business_type=1）：rider 当前位置到取件点的球面距离 + 负载评分。
     * 幂等：已有成功派单记录则直接返回。
     */
    @Transactional
    public DispatchResult dispatchOne(Long orderId) {
        DeliveryOrder order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new IllegalArgumentException("订单不存在"));

        if (!"PENDING".equals(order.getStatus())) {
            return fail(orderId, "订单状态不是待接单，无法派单");
        }

        DispatchRecord existing = dispatchRecordRepository
                .findTopByOrderIdAndSuccessTrueOrderByCreatedAtDesc(orderId);
        if (existing != null) {
            DispatchResult r = new DispatchResult();
            r.setOrderId(orderId);
            r.setRiderId(existing.getRiderId());
            r.setSuccess(true);
            r.setMessage("已派单，幂等返回");
            return r;
        }

        List<Rider> riders = riderRepository.findAvailableRiders();
        if (riders.isEmpty()) {
            return fail(orderId, "无可用骑手");
        }

        boolean isErrand = Integer.valueOf(1).equals(order.getBusinessType());
        double radius = isErrand ? props.getErrandRadiusKm() : props.getLogisticsRadiusKm();

        List<DispatchCandidate> candidates = riders.stream()
                .map(r -> buildCandidate(order, r, isErrand))
                .filter(c -> c.getDistanceKm() <= radius)
                .filter(c -> c.getActiveOrderCount() < props.getMaxActiveOrders())
                .sorted(Comparator.comparingDouble(DispatchCandidate::getScore))
                .toList();

        if (candidates.isEmpty()) {
            return fail(orderId, "派单半径内无可用骑手");
        }

        DispatchCandidate best = candidates.get(0);

        DispatchRecord record = new DispatchRecord();
        record.setOrderId(orderId);
        record.setRiderId(best.getRiderId());
        record.setBusinessType(order.getBusinessType());
        record.setDistanceKm(best.getDistanceKm());
        record.setActiveOrderCount(best.getActiveOrderCount());
        record.setScore(best.getScore());
        record.setSuccess(true);
        record.setCreatedAt(LocalDateTime.now());
        dispatchRecordRepository.save(record);

        order.setRiderId(best.getRiderId());
        order.setStatus("ASSIGNED");
        order.setDispatchedAt(LocalDateTime.now());
        orderRepository.save(order);

        DispatchResult result = new DispatchResult();
        result.setOrderId(orderId);
        result.setRiderId(best.getRiderId());
        result.setBusinessType(order.getBusinessType());
        result.setDistanceKm(best.getDistanceKm());
        result.setActiveOrderCount(best.getActiveOrderCount());
        result.setScore(best.getScore());
        result.setSuccess(true);
        result.setMessage("派单成功");
        return result;
    }

    /**
     * 批量派单：只处理 PENDING 订单，单条失败不影响其他订单。
     */
    @Transactional
    public List<DispatchResult> dispatchAllPending() {
        List<Long> pendingIds = orderRepository.findPendingOrderIds();
        return pendingIds.stream()
                .map(id -> {
                    try {
                        return dispatchOne(id);
                    } catch (Exception e) {
                        return fail(id, e.getMessage());
                    }
                })
                .toList();
    }

    private DispatchCandidate buildCandidate(DeliveryOrder order, Rider rider, boolean isErrand) {
        double distance;
        if (isErrand) {
            distance = haversine(
                    order.getPickupLat(), order.getPickupLng(),
                    rider.getCurrentLat(), rider.getCurrentLng());
        } else {
            int hops = warehouseGraphService.hopCount(
                    rider.getPositionId(), order.getOriginWarehouseId());
            distance = hops == Integer.MAX_VALUE ? Double.MAX_VALUE : hops;
        }

        int active = riderRepository.countActiveOrders(rider.getId());

        // 物流：距离权重更高；跑腿：负载权重更高，体现抢单/派单均衡
        double score = isErrand
                ? distance * 1.0 + active * 2.0
                : distance * 2.0 + active * 1.0;

        return new DispatchCandidate(rider.getId(), distance, active, score);
    }

    private DispatchResult fail(Long orderId, String msg) {
        DispatchResult r = new DispatchResult();
        r.setOrderId(orderId);
        r.setSuccess(false);
        r.setMessage(msg);
        return r;
    }

    private double haversine(double lat1, double lng1, double lat2, double lng2) {
        double R = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return R * c;
    }
}
