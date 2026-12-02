package com.example._003.service;

import com.example._003.entity.Warehouse;
import com.example._003.repository.WarehouseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ManagerService {
    private final WarehouseRepository warehouseRepository;

    public Warehouse addWareHouse(Warehouse warehouse){
        return warehouseRepository.save(warehouse);
    }
}
