package com.example._003.controller;

import com.example._003.dto.ErrandFeeRequest;
import com.example._003.dto.ErrandFeeResponse;
import com.example._003.dto.VerifyCodeRequest;
import com.example._003.service.ErrandFeeService;
import com.example._003.service.ErrandOrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/errand")
@RequiredArgsConstructor
public class ErrandController {

    private final ErrandFeeService errandFeeService;
    private final ErrandOrderService errandOrderService;

    @PostMapping("/fee/estimate")
    public ErrandFeeResponse estimateFee(@RequestBody ErrandFeeRequest req) {
        return errandFeeService.estimate(req);
    }

    @PostMapping("/verify")
    public String verifyAndDeliver(@RequestBody VerifyCodeRequest req) {
        errandOrderService.verifyAndDeliver(req);
        return "核销成功";
    }
}
