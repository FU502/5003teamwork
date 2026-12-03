package com.example._003.service;

import com.example._003.dto.CreateOrderRequest;
import com.example._003.entity.*;
import com.example._003.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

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

        DeliveryOrder deliveryOrder = new DeliveryOrder();

        // 1. 基础信息
        deliveryOrder.setUserId(order.getUserId());
        // type = 0 正常运送， type = 1 跑腿
        deliveryOrder.setBusinessType(order.getBusinessType());
        deliveryOrder.setItemDesc(order.getItemDesc()); // 建议从请求中获取描述，而不是写死

        // 🔥 2. 重量信息与校验
        BigDecimal weight = order.getWeightKg();
        if (weight == null) {
            throw new RuntimeException("请填写物品重量");
        }
        deliveryOrder.setWeightKg(weight);

        // 3. 地址与物品信息
        deliveryOrder.setPickupAddress(order.getPickupAddress());
        deliveryOrder.setDeliveryAddress(order.getDeliveryAddress());

        // 4. 状态与骑手信息
        deliveryOrder.setStatus("PENDING");

        // 5. 时间信息
        deliveryOrder.setCreatedAt(LocalDateTime.now());
        deliveryOrder.setUpdatedAt(LocalDateTime.now());

        // 6. 🔥 路线规划信息
        String startName = order.getPickupAddress();
        String endName = order.getDeliveryAddress();

        // 调用 findRoute 获取类似 "1-2-3" 的路线
        String route = findRoute(startName, endName);
        deliveryOrder.setRoute(route);
        deliveryOrder.setNfRoute(route);

        // 解析路线的首尾节点设置当前位置和下一站
        String[] routeIds = route.split("-");
        deliveryOrder.setCurrentPosition(Long.parseLong(routeIds[0]));
        if (routeIds.length > 1) {
            deliveryOrder.setNextPosition(Long.parseLong(routeIds[1]));
        } else {
            deliveryOrder.setNextPosition(Long.parseLong(routeIds[0]));
        }

        // 7. 🔥 费用计算（根据重量和站点数量）
        // 站段数 = 节点数 - 1 (例如：A-B-C，节点数是3，站段数是2)
        int segmentCount = routeIds.length - 1;
        // 如果起点和终点是同一个站点，至少算1个站段
        if (segmentCount == 0) {
            segmentCount = 1;
        }

        // 获取当前重量对应的单价
        BigDecimal unitPrice = calculateUnitPrice(weight);

        // 预期费用 = 站段数 * 单价
        BigDecimal expectedFee = unitPrice.multiply(new BigDecimal(segmentCount));
        deliveryOrder.setExpectedFee(expectedFee);

        // 最后调用 Repository 保存到数据库
        return orderRepo.save(deliveryOrder);
    }

    /**
     * 根据重量计算单价
     * 0-20 (包含20): 10
     * 20-40 (包含40): 20
     * 40以上: 30
     */
    private BigDecimal calculateUnitPrice(BigDecimal weight) {
        // 重量小于等于 20
        if (weight.compareTo(new BigDecimal("20")) <= 0) {
            return new BigDecimal("10");
        }
        // 重量大于 20 且 小于等于 40
        else if (weight.compareTo(new BigDecimal("40")) <= 0) {
            return new BigDecimal("20");
        }
        // 重量大于 40
        else {
            return new BigDecimal("30");
        }
    }

    /**
     * 查找两点之间的最短路线
     * @param startName 起点仓库名称
     * @param endName 终点仓库名称
     * @return 格式如 "1-2-3" 的路线ID字符串，若不可达返回 null
     */
    public String findRoute(String startName, String endName) {
        // 1. 查库获取起点和终点
        Warehouse start = warehouseRepo.findByName(startName)
                .orElseThrow(() -> new RuntimeException("起点仓库不存在：" + startName));
        Warehouse end = warehouseRepo.findByName(endName)
                .orElseThrow(() -> new RuntimeException("终点仓库不存在：" + endName));

        if (start.getId().equals(end.getId())) {
            return String.valueOf(start.getId());
        }

        // 2. 获取所有仓库构建图
        List<Warehouse> allWarehouses = warehouseRepo.findAll();

        // 使用 Map 构建邻接表：仓库ID -> 相邻的仓库ID列表
        Map<Long, List<Long>> graph = new HashMap<>();
        for (Warehouse w : allWarehouses) {
            graph.put(w.getId(), new ArrayList<>());
        }

        // 3. 根据规则建立连接
        for (Warehouse w1 : allWarehouses) {
            for (Warehouse w2 : allWarehouses) {
                if (w1.getId().equals(w2.getId())) continue;

                // 规则 1：如果双方都是 level=1，则互通
                if (w1.getLevel() == 1 && w2.getLevel() == 1) {
                    graph.get(w1.getId()).add(w2.getId());
                }
                // 规则 2：上下级关系（w1 是 w2 的父级，或者 w2 是 w1 的父级）
                else if ((w1.getId().equals(w2.getParentId())) || (w2.getId().equals(w1.getParentId()))) {
                    graph.get(w1.getId()).add(w2.getId());
                }
            }
        }

        // 4. 使用 BFS 寻找最短路径
        Queue<Long> queue = new LinkedList<>();
        Map<Long, Long> parentMap = new HashMap<>(); // 记录路径：子节点 -> 父节点
        Set<Long> visited = new HashSet<>();

        queue.offer(start.getId());
        visited.add(start.getId());
        parentMap.put(start.getId(), null);

        boolean found = false;
        while (!queue.isEmpty()) {
            Long currentId = queue.poll();

            // 找到终点
            if (currentId.equals(end.getId())) {
                found = true;
                break;
            }

            // 遍历相邻节点
            List<Long> neighbors = graph.get(currentId);
            if (neighbors != null) {
                for (Long neighbor : neighbors) {
                    if (!visited.contains(neighbor)) {
                        visited.add(neighbor);
                        parentMap.put(neighbor, currentId); // 记录来时的路
                        queue.offer(neighbor);
                    }
                }
            }
        }

        if (!found) {
            throw new RuntimeException("无法找到从 " + startName + " 到 " + endName + " 的路线");
        }

        // 5. 回溯路径
        LinkedList<Long> path = new LinkedList<>();
        Long curr = end.getId();
        while (curr != null) {
            path.addFirst(curr); // 从头插入，保证顺序是从 start 到 end
            curr = parentMap.get(curr);
        }

        // 6. 拼接成字符串 "1-2-3"
        StringBuilder routeBuilder = new StringBuilder();
        for (int i = 0; i < path.size(); i++) {
            routeBuilder.append(path.get(i));
            if (i < path.size() - 1) {
                routeBuilder.append("-");
            }
        }

        return routeBuilder.toString();
    }

//    查询运输订单
    /**
     * 根据骑手当前所在地和目的地，查询顺路的待接单订单
     * @param riderId 骑手ID
     * @param destWarehouseName 目的地仓库名称
     * @return 符合条件的订单列表
     */
    public List<DeliveryOrder> findMatchingOrders(Long riderId, String destWarehouseName) {
        // 1. 查出骑手信息（获取骑手当前所在的 positionId）
        Rider rider = riderRepo.findById(riderId)
                .orElseThrow(() -> new RuntimeException("骑手不存在"));

        // 2. 查出目的地的 Warehouse
        Warehouse destWarehouse = warehouseRepo.findByName(destWarehouseName)
                .orElseThrow(() -> new RuntimeException("目的地仓库不存在"));

        // 3. 如果骑手当前没有所在位置（通常必填，如果有null则抛错）
        if (rider.getPositionId() == null) {
            throw new RuntimeException("骑手当前没有所在位置");
        }

        // 4. 调用 Repository 查询
        return orderRepo.findAvailableOrdersForRider(rider.getPositionId(), destWarehouse.getId());
    }

    /**
     * 批量派单：一次性接多个订单，只生成一条 DispatchRecord
     */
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

        // 校验所有订单的起点和目的地是否一致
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
            } else if (!commonStart.equals(order.getCurrentPosition()) || !commonEnd.equals(order.getNextPosition())) {
                throw new RuntimeException("所选订单路线不一致，无法合并配送");
            }
        }

        // 1. 更新所有订单：绑定骑手和状态
        for (DeliveryOrder order : orders) {
            order.setRiderId(riderId);
            order.setStatus("ACCEPTED");
            order.setUpdatedAt(LocalDateTime.now());
        }
        orderRepo.saveAll(orders);

        // 2. 更新骑手状态
        rider.setStatus("BUSY");
        riderRepo.save(rider);

        // 3. 🔥 生成唯一的 DispatchRecord
        DispatchRecord record = new DispatchRecord();
        record.setRiderId(riderId);
        // 把 List<Long> 转换成逗号分隔的字符串 "1,2,3"
        record.setOrders(orderIds.stream().map(String::valueOf).collect(Collectors.joining(",")));
        record.setStartPosition(commonStart);
        record.setEndPosition(commonEnd);
        record.setStatus("DISPATCHED");
        record.setCreatedAt(LocalDateTime.now());

        return dispatchRepo.save(record);
    }

    /**
     * 完成送达：骑手送完这批订单，释放骑手，推进订单进度
     * @param dispatchRecordId 派单记录的主键 ID
     */
    @Transactional
    public void deliverBatch(Long dispatchRecordId) {
        // 1. 获取唯一的派单记录
        DispatchRecord record = dispatchRepo.findById(dispatchRecordId)
                .orElseThrow(() -> new RuntimeException("行程记录不存在"));

        if ("COMPLETED".equals(record.getStatus())) {
            throw new RuntimeException("该趟行程已完成，请勿重复操作");
        }

        record.setStatus("COMPLETED");
        record.setFinishTime(LocalDateTime.now());
        dispatchRepo.save(record);

        // 2. 解析出这批订单的 ID
        String[] orderIdStrings = record.getOrders().split(",");
        List<Long> orderIds = Arrays.stream(orderIdStrings).map(Long::parseLong).toList();
        List<DeliveryOrder> orders = orderRepo.findAllById(orderIds);

        // 3. 释放骑手
        Rider rider = riderRepo.findById(record.getRiderId()).orElseThrow();
        rider.setStatus("free");
        riderRepo.save(rider);

        // 4. 推进订单的路线和状态
        for (DeliveryOrder order : orders) {
            String nfRoute = order.getNfRoute();
            String[] routeNodes = nfRoute.split("-");

            if (routeNodes.length <= 1) {
                // 已经到达最终目的地
                order.setStatus("DELIVERED");
                order.setNfRoute("");
                order.setNextPosition(null);
            } else {
                // 还有下一段，准备交接给下一位骑手
                StringBuilder newNfRoute = new StringBuilder();
                for (int i = 1; i < routeNodes.length; i++) {
                    newNfRoute.append(routeNodes[i]);
                    if (i < routeNodes.length - 1) newNfRoute.append("-");
                }

                order.setNfRoute(newNfRoute.toString());
                order.setCurrentPosition(order.getNextPosition());
                order.setNextPosition(Long.parseLong(newNfRoute.toString().split("-")[0]));
                order.setStatus("PENDING"); // 回到待接单池
                order.setRiderId(null);
            }
            order.setUpdatedAt(LocalDateTime.now());
        }
        orderRepo.saveAll(orders);
    }

    /**
     * 骑手查看当前正在进行的行程
     */
    public DispatchRecord getCurrentDispatch(Long riderId) {
        // 查最新一条未完成的记录
        return dispatchRepo.findFirstByRiderIdAndStatusNotOrderByCreatedAtDesc(riderId, "COMPLETED")
                .orElseThrow(() -> new RuntimeException("该骑手目前没有进行中的派送任务"));
    }

    /**
     * 根据行程 ID 完成送达
     */
    @Transactional
    public String deliverByDispatchId(Long dispatchId, long riderId) {
        DispatchRecord record = dispatchRepo.findById(dispatchId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "行程记录不存在"));
        if (!Objects.equals(record.getRiderId(), riderId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无法操作其他骑手的行程");
        }

        if ("COMPLETED".equals(record.getStatus())) {
            throw new RuntimeException("该行程已完成，请勿重复操作");
        }

        if (!"DISPATCHED".equals(record.getStatus())) {
            throw new RuntimeException("该行程尚未取货，无法送达");
        }

        // 2. 调用之前的 deliverBatch 方法（假设你的 deliverBatch 内部已经做了状态更新、订单路线推进、骑手释放的操作）
        deliverBatch(dispatchId);
        return "success finished orders";
    }

}