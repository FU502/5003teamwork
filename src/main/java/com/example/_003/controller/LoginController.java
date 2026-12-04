package com.example._003.controller;

import com.example._003.dto.LoginRequest;
import com.example._003.dto.LoginResponse;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.annotation.DeclareError;
import org.springframework.web.bind.annotation.*;
import com.example._003.entity.*;
import com.example._003.service.*;
import java.util.List;

@RestController
@RequestMapping("/api/login")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class LoginController {

    private final LoginService loginService;

    @PostMapping("/UserLogin")
    public LoginResponse userLogin(@RequestBody LoginRequest loginRequest){
        return loginService.userLogin(loginRequest.getPhone(),loginRequest.getPassword());
    }

    @PostMapping("/RiderLogin")
    public LoginResponse riderLogin(@RequestBody LoginRequest loginRequest){
        return loginService.riderLogin(loginRequest.getPhone(),loginRequest.getPassword());
    }

    @PostMapping("/CourierLogin")
    public LoginResponse courierLogin(@RequestBody LoginRequest loginRequest){
        return loginService.courierLogin(loginRequest.getPhone(), loginRequest.getPassword());
    }
}
