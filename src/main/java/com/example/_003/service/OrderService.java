package com.example._003.service;

import com.example._003.dto.CreateOrderRequest;
import com.example._003.entity.*;
import com.example._003.repository.*;
import com.example._003.utils.NearestStationUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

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
    public DeliveryOrder createOrder(CreateOrderRequest order) {
        if (!userRepo.existsById(order.getUserId())) {
            throw new RuntimeException("用户不存在");
        }
        if (order.getWeightKg() == null) {
            throw new RuntimeException("请填写物品重量");
        }
        if (order.getPickupLongitude() == null || order.getPickupLatitude() == null
                || order.getDeliveryLongitude() == null || order.getDeliveryLatitude() == null) {
            throw new RuntimeException("请选择寄件和收件地址坐标");
        }

        DeliveryOrder deliveryOrder = new DeliveryOrder();
        deliveryOrder.setUserId(order.getUserId());
        deliveryOrder.setBusinessType(order.getBusinessType());
        deliveryOrder.setItemDesc(order.getItemDesc());
        deliveryOrder.setWeightKg(order.getWeightKg());

        // 真实地址
        deliveryOrder.setPickupRealAddress(order.getPickupRealAddress());
        deliveryOrder.setPickupLongitude(order.getPickupLongitude());
        deliveryOrder.setPickupLatitude(order.getPickupLatitude());
        deliveryOrder.setDeliveryRealAddress(order.getDeliveryRealAddress());
        deliveryOrder.setDeliveryLongitude(order.getDeliveryLongitude());
        deliveryOrder.setDeliveryLatitude(order.getDeliveryLatitude());

        // 1. 用坐标找最近站点
        List<Warehouse> allWarehouses = warehouseRepo.findAll();
        if (allWarehouses.isEmpty()) {
            throw new RuntimeException("系统暂无可用站点");
        }
        Warehouse pickupStation = NearestStationUtil.findNearest(
                allWarehouses, order.getPickupLongitude(), order.getPickupLatitude());
        Warehouse deliveryStation = NearestStationUtil.findNearest(
                allWarehouses, order.getDeliveryLongitude(), order.getDeliveryLatitude());
        if (pickupStation == null || deliveryStation == null) {
            throw new RuntimeException("无法匹配最近站点");
        }

        deliveryOrder.setPickupWarehouseId(pickupStation.getId());
        deliveryOrder.setDeliveryWarehouseId(deliveryStation.getId());
        deliveryOrder.setPickupAddress(pickupStation.getName());
        deliveryOrder.setDeliveryAddress(deliveryStation.getName());

        // 2. 干线路线
        String route = findRoute(pickupStation.getName(), deliveryStation.getName());
        deliveryOrder.setRoute(route);
        deliveryOrder.setNfRoute(route);

        String[] routeIds = route.split("-");
        deliveryOrder.setCurrentPosition(Long.parseLong(routeIds[0]));
        if (routeIds.length > 1) {
            deliveryOrder.setNextPosition(Long.parseLong(routeIds[1]));
        } else {
            deliveryOrder.setNextPosition(Long.parseLong(routeIds[0]));
        }

        // 3. 费用 = 干线费（站段数×单价） + 末端两段固定费
        int segmentCount = Math.max(routeIds.length - 1, 1);
        BigDecimal unitPrice = calculateUnitPrice(order.getWeightKg());
        BigDecimal trunkFee = unitPrice.multiply(new BigDecimal(segmentCount));
        BigDecimal endFee = new BigDecimal("10"); // 两段末端各5元
        deliveryOrder.setExpectedFee(trunkFee.add(endFee));

        // 4. 状态：等待快递员上门取件
        deliveryOrder.setStatus("WAITING_PICKUP_COURIER");
        deliveryOrder.setRiderId(-1L);
        deliveryOrder.setCreatedAt(LocalDateTime.now());
        deliveryOrder.setUpdatedAt(LocalDateTime.now());

        return orderRepo.save(deliveryOrder);
    }

    private BigDecimal calculateUnitPrice(BigDecimal weight) {
        if (weight.compareTo(new BigDecimal("20")) <= 0) return new BigDecimal("10");
        if (weight.compareTo(new BigDecimal("40")) <= 0) return new BigDecimal("20");
        return new BigDecimal("30");
    }

    /** 查找两点之间的最短路线（原逻辑不变） */
    public String findRoute(String startName, String endName) {
        Warehouse start = warehouseRepo.findByName(startName)
                .orElseThrow(() -> new RuntimeException("起点仓库不存在：" + startName));
        Warehouse end = warehouseRepo.findByName(endName)
                .orElseThrow(() -> new RuntimeException("终点仓库不存在：" + endName));

        if (start.getId().equals(end.getId())) {
            return String.valueOf(start.getId());
        }

        List<Warehouse> allWarehouses = warehouseRepo.findAll();
        Map<Long, List<Long>> graph = new HashMap<>();
        for (Warehouse w : allWarehouses) {
            graph.put(w.getId(), new ArrayList<>());
        }
        for (Warehouse w1 : allWarehouses) {
            for (Warehouse w2 : allWarehouses) {
                if (w1.getId().equals(w2.getId())) continue;
                if (w1.getLevel() == 1 && w2.getLevel() == 1) {
                    graph.get(w1.getId()).add(w2.getId());
                } else if ((w1.getId().equals(w2.getParentId()))
                        || (w2.getId().equals(w1.getParentId()))) {
                    graph.get(w1.getId()).add(w2.getId());
                }
            }
        }

        Queue<Long> queue = new LinkedList<>();
        Map<Long, Long> parentMap = new HashMap<>();
        Set<Long> visited = new HashSet<>();
        queue.offer(start.getId());
        visited.add(start.getId());
        parentMap.put(start.getId(), null);

        boolean found = false;
        while (!queue.isEmpty()) {
            Long currentId = queue.poll();
            if (currentId.equals(end.getId())) {
                found = true;
                break;
            }
            List<Long> neighbors = graph.get(currentId);
            if (neighbors != null) {
                for (Long neighbor : neighbors) {
                    if (!visited.contains(neighbor)) {
                        visited.add(neighbor);
                        parentMap.put(neighbor, currentId);
                        queue.offer(neighbor);
                    }
                }
            }
        }
        if (!found) {
            throw new RuntimeException("无法找到从 " + startName + " 到 " + endName + " 的路线");
        }

        LinkedList<Long> path = new LinkedList<>();
        Long curr = end.getId();
        while (curr != null) {
            path.addFirst(curr);
            curr = parentMap.get(curr);
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < path.size(); i++) {
            sb.append(path.get(i));
            if (i < path.size() - 1) sb.append("-");
        }
        return sb.toString();
    }

    public List<DeliveryOrder> findMatchingOrders(Long riderId, String destWarehouseName) {
        Rider rider = riderRepo.findById(riderId)
                .orElseThrow(() -> new RuntimeException("骑手不存在"));
        Warehouse destWarehouse = warehouseRepo.findByName(destWarehouseName)
                .orElseThrow(() -> new RuntimeException("目的地仓库不存在"));
        if (rider.getPositionId() == null) {
            throw new RuntimeException("骑手当前没有所在位置");
        }
        return orderRepo.findAvailableOrdersForRider(rider.getPositionId(), destWarehouse.getId());
    }

    /** 批量派单（干线） */
    @Transactional
    public DispatchRecord dispatchBatch(Long riderId, List<Long> orderIds) {
        if (orderIds == null || orderIds.isEmpty()) {
            throw new RuntimeException("请选择要接的订单");
        }
        Rider rider = riderRepo.findById(riderId)
                .orElseThrow(() -> new RuntimeException("骑手不存在"));
        if ("BUSY".equals(rider.getStatus())) {
            throw new RuntimeException("骑手当前忙碌，无法接新单");
        }

        List<DeliveryOrder> orders = orderRepo.findAllById(orderIds);
        if (orders.size() != orderIds.size()) {
            throw new RuntimeException("部分订单不存在");
        }

        Long commonStart = null;
        Long commonEnd = null;
        for (DeliveryOrder order : orders) {
            if (!"PENDING".equals(order.getStatus())) {
                throw new RuntimeException("订单 " + order.getId() + " 状态不可接");
            }
            if (!rider.getPositionId().equals(order.getCurrentPosition())) {
                throw new RuntimeException("订单 " + order.getId() + " 不在您当前所在站点");
            }
            if (commonStart == null) {
                commonStart = order.getCurrentPosition();
                commonEnd = order.getNextPosition();
            } else if (!commonStart.equals(order.getCurrentPosition())
                    || !commonEnd.equals(order.getNextPosition())) {
                throw new RuntimeException("所选订单路线不一致，无法合并配送");
            }
        }

        for (DeliveryOrder order : orders) {
            order.setRiderId(riderId);
            order.setStatus("ACCEPTED");
            order.setUpdatedAt(LocalDateTime.now());
        }
        orderRepo.saveAll(orders);

        rider.setStatus("BUSY");
        riderRepo.save(rider);

        DispatchRecord record = new DispatchRecord();
        record.setRiderId(riderId);
        record.setOrders(orderIds.stream().map(String::valueOf).collect(Collectors.joining(",")));
        record.setStartPosition(commonStart);
        record.setEndPosition(commonEnd);
        record.setStatus("DISPATCHED");
        record.setCreatedAt(LocalDateTime.now());
        return dispatchRepo.save(record);
    }

    /** 完成送达（干线）—— 终点改为转入末端配送 */
    @Transactional
    public void deliverBatch(Long dispatchRecordId) {
        DispatchRecord record = dispatchRepo.findById(dispatchRecordId)
                .orElseThrow(() -> new RuntimeException("行程记录不存在"));
        if ("COMPLETED".equals(record.getStatus())) {
            throw new RuntimeException("该趟行程已完成，请勿重复操作");
        }

        record.setStatus("COMPLETED");
        record.setFinishTime(LocalDateTime.now());
        dispatchRepo.save(record);

        String[] orderIdStrings = record.getOrders().split(",");
        List<Long> orderIds = Arrays.stream(orderIdStrings).map(Long::parseLong).toList();
        List<DeliveryOrder> orders = orderRepo.findAllById(orderIds);

        Rider rider = riderRepo.findById(record.getRiderId()).orElseThrow();
        rider.setStatus("free");
        riderRepo.save(rider);

        for (DeliveryOrder order : orders) {
            String nfRoute = order.getNfRoute();
            String[] routeNodes = nfRoute == null || nfRoute.isBlank()
                    ? new String[0] : nfRoute.split("-");

            if (routeNodes.length <= 1) {
                // 干线结束 → 转入末端配送
                order.setStatus("WAITING_DELIVERY_COURIER");
                order.setNfRoute("");
                order.setNextPosition(null);
                order.setCurrentPosition(order.getDeliveryWarehouseId());
            } else {
                StringBuilder newNfRoute = new StringBuilder();
                for (int i = 1; i < routeNodes.length; i++) {
                    newNfRoute.append(routeNodes[i]);
                    if (i < routeNodes.length - 1) newNfRoute.append("-");
                }
                order.setNfRoute(newNfRoute.toString());
                order.setCurrentPosition(order.getNextPosition());
                order.setNextPosition(Long.parseLong(newNfRoute.toString().split("-")[0]));
                order.setStatus("PENDING");
                order.setRiderId(-1L);
            }
            order.setUpdatedAt(LocalDateTime.now());
        }
        orderRepo.saveAll(orders);
    }

    public DispatchRecord getCurrentDispatch(Long riderId) {
        return dispatchRepo.findFirstByRiderIdAndStatusNotOrderByCreatedAtDesc(riderId, "COMPLETED")
                .orElseThrow(() -> new RuntimeException("该骑手目前没有进行中的派送任务"));
    }

    @Transactional
    public String deliverByDispatchId(Long dispatchId) {
        DispatchRecord record = dispatchRepo.findById(dispatchId)
                .orElseThrow(() -> new RuntimeException("行程记录不存在"));
        if ("COMPLETED".equals(record.getStatus())) {
            throw new RuntimeException("该行程已完成，请勿重复操作");
        }
        if (!"DISPATCHED".equals(record.getStatus())) {
            throw new RuntimeException("该行程尚未取货，无法送达");
        }
        deliverBatch(dispatchId);
        return "success finished orders";
    }
}