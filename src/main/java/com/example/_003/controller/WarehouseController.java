package com.example._003.controller;

import com.example._003.entity.Warehouse;
import com.example._003.service.WarehouseService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/warehouse")
@RequiredArgsConstructor
@CrossOrigin(origins = "http://localhost:5173")
public class WarehouseController {

    final private WarehouseService warehouseService;

    //查询所有仓库
    @GetMapping("/getWarehouse")
    public List<Warehouse> getWarehouse(){
        return warehouseService.getWarehouse();
    }
}
