package com.example._003.controller;

import com.example._003.dto.DispatchResult;
import com.example._003.service.AutoDispatchService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/dispatch")
@RequiredArgsConstructor
public class DispatchController {

    private final AutoDispatchService autoDispatchService;

    @PostMapping("/order/{orderId}")
    public DispatchResult dispatchOne(@PathVariable Long orderId) {
        return autoDispatchService.dispatchOne(orderId);
    }

    @PostMapping("/pending")
    public List<DispatchResult> dispatchAllPending() {
        return autoDispatchService.dispatchAllPending();
    }
}
