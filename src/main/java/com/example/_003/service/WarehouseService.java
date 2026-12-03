package com.example._003.service;

import com.example._003.entity.Warehouse;
import com.example._003.repository.WarehouseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class WarehouseService {

    private final WarehouseRepository warehouseRepository;

    public List<Warehouse> getWarehouse(){
        return warehouseRepository.findAll();
    }
}
