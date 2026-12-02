package com.example._003.controller;

import com.example._003.service.ManagerService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import com.example._003.entity.*;

@RestController
@RequestMapping("/api/Manager")
@RequiredArgsConstructor
@CrossOrigin(origins = "http://localhost:5173")
public class ManagerController {

    private final ManagerService managerService;

    @PostMapping("/AddWareHouse")
    public Warehouse addWareHouse(@RequestBody Warehouse warehouse){
        return managerService.addWareHouse(warehouse);
    }
}
