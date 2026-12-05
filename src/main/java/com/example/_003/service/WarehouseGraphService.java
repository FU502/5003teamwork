package com.example._003.service;

import com.example._003.entity.Warehouse;
import com.example._003.repository.WarehouseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
@RequiredArgsConstructor
public class WarehouseGraphService {

    private final WarehouseRepository warehouseRepository;

    /**
     * BFS 计算两个仓库之间的最短路径（最少跳数）。
     * 返回 null 表示不连通。
     */
    public List<Long> bfsShortestPath(Long fromWarehouseId, Long toWarehouseId) {
        if (Objects.equals(fromWarehouseId, toWarehouseId)) {
            return List.of(fromWarehouseId);
        }
        List<Warehouse> all = warehouseRepository.findAll();
        Map<Long, List<Long>> adj = buildAdjacency(all);

        Queue<Long> queue = new LinkedList<>();
        Map<Long, Long> parent = new HashMap<>();
        Set<Long> visited = new HashSet<>();
        queue.offer(fromWarehouseId);
        visited.add(fromWarehouseId);

        while (!queue.isEmpty()) {
            Long cur = queue.poll();
            for (Long next : adj.getOrDefault(cur, List.of())) {
                if (visited.add(next)) {
                    parent.put(next, cur);
                    if (next.equals(toWarehouseId)) {
                        return reconstruct(parent, fromWarehouseId, toWarehouseId);
                    }
                    queue.offer(next);
                }
            }
        }
        return null;
    }

    /**
     * 返回两仓库间最少跳数；不连通返回 Integer.MAX_VALUE。
     */
    public int hopCount(Long fromWarehouseId, Long toWarehouseId) {
        List<Long> path = bfsShortestPath(fromWarehouseId, toWarehouseId);
        return path == null ? Integer.MAX_VALUE : path.size() - 1;
    }

    private Map<Long, List<Long>> buildAdjacency(List<Warehouse> warehouses) {
        Map<Long, List<Long>> adj = new HashMap<>();
        for (Warehouse w : warehouses) {
            adj.computeIfAbsent(w.getId(), k -> new ArrayList<>());
            if (w.getParentId() != null) {
                adj.get(w.getId()).add(w.getParentId());
                adj.computeIfAbsent(w.getParentId(), k -> new ArrayList<>()).add(w.getId());
            }
        }
        return adj;
    }

    private List<Long> reconstruct(Map<Long, Long> parent, Long start, Long end) {
        LinkedList<Long> path = new LinkedList<>();
        Long cur = end;
        while (cur != null) {
            path.addFirst(cur);
            if (cur.equals(start)) break;
            cur = parent.get(cur);
        }
        return path;
    }
}
