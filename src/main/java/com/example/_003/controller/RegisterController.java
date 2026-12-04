package com.example._003.controller;

import com.example._003.common.Result;
import com.example._003.dto.RegisterRequest;
import com.example._003.entity.AppUser;
import com.example._003.entity.Rider;
import com.example._003.service.RegisterService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/register")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class RegisterController {

    private final RegisterService registerService;

    @PostMapping("/UserRegister")
    public Result<AppUser> registerUser(@RequestBody RegisterRequest req) {
        // 直接调用，如果报错，全局异常处理器会自动捕获并返回统一格式
        AppUser user = registerService.registerUser(req);

        // 为了安全，不要把密码密文传给前端
        user.setPassword(null);

        return Result.success(user);
    }

    @PostMapping("/RiderRegister")
    public Result<Rider> registerRider(@RequestBody RegisterRequest req) {
        // 直接调用，如果报错，全局异常处理器会自动捕获并返回统一格式
        Rider rider = registerService.registerRider(req);

        // 为了安全，不要把密码密文传给前端
        rider.setPassword(null);

        return Result.success(rider);
    }

    @PostMapping("/CourierRegister")
    public Result<com.example._003.entity.Courier> registerCourier(@RequestBody RegisterRequest req) {
        com.example._003.entity.Courier courier = registerService.registerCourier(req);
        courier.setPassword(null);
        return Result.success(courier);
    }
}