package com.example._003.service;

import com.example._003.dto.CreateOrderRequest;
import com.example._003.dto.OrderPage;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.security.SecureRandom;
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

    private static final SecureRandom RANDOM = new SecureRandom();

    @Transactional(readOnly = true)
    public OrderPage listUserOrders(long userId, int page, int pageSize) {
        return OrderPage.from(orderRepo.findByUserId(userId, OrderPage.request(page, pageSize)));
    }

    @Transactional(readOnly = true)
    public DeliveryOrder getUserOrder(long userId, long orderId) {
        return orderRepo.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "订单不存在"));
    }

    /** 创建订单 */
    @Transactional
    public DeliveryOrder createOrder(long userId, CreateOrderRequest order) {
        if (!userRepo.existsById(userId)) {
            throw new RuntimeException("用户不存在");
        }
        if (!"0".equals(order.getBusinessType()) && !"1".equals(order.getBusinessType())) {
            throw new RuntimeException("businessType 必须是 0（物流）或 1（跑腿）");
        }
        if ("0".equals(order.getBusinessType())
                && (order.getWeightKg() == null || order.getWeightKg().signum() <= 0)) {
            throw new RuntimeException("请填写大于零的物品重量");
        }
        if (order.getPickupRealAddress() == null || order.getPickupRealAddress().isBlank()
                || order.getDeliveryRealAddress() == null || order.getDeliveryRealAddress().isBlank()) {
            throw new RuntimeException("请填写寄件和收件地址");
        }
        if (order.getPickupLongitude() == null || order.getPickupLatitude() == null
                || order.getDeliveryLongitude() == null || order.getDeliveryLatitude() == null) {
            throw new RuntimeException("请选择寄件和收件地址坐标");
        }

        DeliveryOrder deliveryOrder = new DeliveryOrder();
        deliveryOrder.setUserId(userId);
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

        deliveryOrder.setRiderId(-1L);
        deliveryOrder.setCreatedAt(LocalDateTime.now());
        deliveryOrder.setUpdatedAt(deliveryOrder.getCreatedAt());

        if ("1".equals(order.getBusinessType())) {
            String errandType = order.getErrandType();
            if (errandType == null || !Set.of("buy", "send", "collect").contains(errandType)) {
                throw new RuntimeException("请选择跑腿类型 buy、send 或 collect");
            }
            if (order.getPickupCode() != null && order.getPickupCode().length() > 255) {
                throw new RuntimeException("取件备注不能超过 255 个字符");
            }
            deliveryOrder.setErrandType(errandType);
            deliveryOrder.setPickupCode(order.getPickupCode());
            deliveryOrder.setVerifyCode(String.format(Locale.ROOT, "%04d", RANDOM.nextInt(10_000)));
            deliveryOrder.setPickupAddress(order.getPickupRealAddress());
            deliveryOrder.setDeliveryAddress(order.getDeliveryRealAddress());
            deliveryOrder.setStatus("ERRAND_PENDING");
            return orderRepo.save(deliveryOrder);
        }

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

    @Transactional(readOnly = true)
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
        if (orderIds.stream().anyMatch(id -> id == null || id <= 0)
                || new HashSet<>(orderIds).size() != orderIds.size()) {
            throw new RuntimeException("订单编号必须有效且不能重复");
        }
        String orderList = orderIds.stream().map(String::valueOf).collect(Collectors.joining(","));
        if (orderList.length() > 1000) {
            throw new RuntimeException("本批次订单数量超出行程记录容量");
        }

        Rider rider = lockRider(riderId);
        if ("BUSY".equalsIgnoreCase(rider.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "骑手当前忙碌，无法接新单");
        }

        List<DeliveryOrder> orders = lockOrders(orderIds);
        if (rider.getPositionId() == null) {
            throw new RuntimeException("骑手当前没有所在位置");
        }

        Long commonStart = null;
        Long commonEnd = null;
        for (DeliveryOrder order : orders) {
            if (!"PENDING".equals(order.getStatus())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "订单 " + order.getId() + " 状态不可接");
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
        record.setOrders(orderList);
        record.setStartPosition(commonStart);
        record.setEndPosition(commonEnd);
        record.setStatus("DISPATCHED");
        record.setCreatedAt(LocalDateTime.now());
        return dispatchRepo.save(record);
    }

    /** 完成干线的一段；到站后转入末端配送或返回下一段待接单池。 */
    @Transactional
    public String deliverByDispatchId(long riderId, long dispatchId) {
        Rider rider = lockRider(riderId);
        DispatchRecord record = dispatchRepo.findByIdForUpdate(dispatchId)
                .filter(dispatch -> Objects.equals(dispatch.getRiderId(), riderId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "行程记录不存在"));
        if (!"DISPATCHED".equals(record.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "该行程当前不可送达");
        }

        List<Long> orderIds = Arrays.stream(record.getOrders().split(",")).map(Long::parseLong).toList();
        List<DeliveryOrder> orders = lockOrders(orderIds);
        LocalDateTime now = LocalDateTime.now();
        for (DeliveryOrder order : orders) {
            if (!"ACCEPTED".equals(order.getStatus()) || !Objects.equals(order.getRiderId(), riderId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "订单状态或骑手已变化");
            }
            String suffix = order.getNfRoute();
            String[] nodes = suffix == null ? new String[0] : suffix.split("-");
            if (nodes.length < 2
                    || !Objects.equals(Long.valueOf(nodes[0]), record.getStartPosition())
                    || !Objects.equals(Long.valueOf(nodes[1]), record.getEndPosition())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "行程与订单剩余路线不一致");
            }

            order.setCurrentPosition(record.getEndPosition());
            order.setRiderId(-1L);
            order.setUpdatedAt(now);
            if (nodes.length == 2) {
                order.setNfRoute("");
                order.setNextPosition(null);
                order.setStatus("WAITING_DELIVERY_COURIER");
            } else {
                order.setNfRoute(String.join("-", Arrays.copyOfRange(nodes, 1, nodes.length)));
                order.setNextPosition(Long.valueOf(nodes[2]));
                order.setStatus("PENDING");
            }
        }

        record.setStatus("COMPLETED");
        record.setFinishTime(now);
        rider.setPositionId(record.getEndPosition());
        rider.setStatus("free");
        return "success finished orders";
    }

    @Transactional(readOnly = true)
    public DispatchRecord getCurrentDispatch(Long riderId) {
        return dispatchRepo.findFirstByRiderIdAndStatusNotOrderByCreatedAtDesc(riderId, "COMPLETED")
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "该骑手目前没有进行中的派送任务"));
    }

    private Rider lockRider(long riderId) {
        return riderRepo.findByIdForUpdate(riderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "骑手不存在"));
    }

    private List<DeliveryOrder> lockOrders(List<Long> orderIds) {
        return orderIds.stream()
                .sorted()
                .map(id -> orderRepo.findByIdForUpdate(id)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "订单不存在：" + id)))
                .toList();
    }
}
