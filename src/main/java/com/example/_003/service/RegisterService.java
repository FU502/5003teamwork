package com.example._003.service;

import com.example._003.dto.RegisterRequest;
import com.example._003.entity.AppUser;
import com.example._003.entity.Rider;
import com.example._003.entity.Warehouse;
import com.example._003.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class RegisterService {

    private final AppUserRepository userRepo;
    private final RiderRepository riderRepo;
    private final PasswordEncoder passwordEncoder;
    private final WarehouseRepository warehouseRepository;
    // 新增依赖
    private final CourierRepository courierRepo;

    /** 用户注册 */
    public AppUser registerUser(RegisterRequest req) {
        if (req.getPhone() == null || req.getPassword() == null || req.getPassword().isBlank()) {
            throw new RuntimeException("手机号和密码不能为空");
        }
        if (userRepo.existsByPhone(req.getPhone())) {
            throw new RuntimeException("该手机号已注册");
        }
        AppUser user = new AppUser();
        user.setPhone(String.valueOf(req.getPhone()));
        user.setPassword(passwordEncoder.encode(req.getPassword())); // 加密存储
        user.setNickname(req.getName());
        user.setCreatedAt(LocalDateTime.now());
        return userRepo.save(user);
    }

    /** 骑手注册 */
    public Rider registerRider(RegisterRequest req) {
        if (req.getPhone() == null || req.getPassword() == null || req.getPassword().isBlank()) {
            throw new RuntimeException("手机号和密码不能为空");
        }
        if (riderRepo.existsByPhone(req.getPhone())) {
            throw new RuntimeException("该手机号已注册");
        }
        Rider rider = new Rider();
        rider.setPhone(String.valueOf(req.getPhone()));
        rider.setPassword(passwordEncoder.encode(req.getPassword())); // 加密存储
        rider.setName(req.getName());
        rider.setStatus("free");
        rider.setCreatedAt(LocalDateTime.now());
        Warehouse warehouse = warehouseRepository.findByName(req.getPosition())
                .orElseThrow(() -> new RuntimeException("无注册地点"));
        rider.setPositionId(warehouse.getId());
        rider.setRating(BigDecimal.valueOf(3.0));//评分
        return riderRepo.save(rider);
    }

    /** 快递员注册（末端配送员） */
    public com.example._003.entity.Courier registerCourier(RegisterRequest req) {
        if (req.getPhone() == null || req.getPassword() == null || req.getPassword().isBlank()) {
            throw new RuntimeException("手机号和密码不能为空");
        }
        if (courierRepo.existsByPhone(req.getPhone())) {
            throw new RuntimeException("该手机号已注册");
        }
        com.example._003.entity.Courier courier = new com.example._003.entity.Courier();
        courier.setPhone(req.getPhone());
        courier.setPassword(passwordEncoder.encode(req.getPassword()));
        courier.setName(req.getName());
        courier.setStatus("free");
        courier.setCreatedAt(LocalDateTime.now());

        // 所属站点
        Warehouse station = warehouseRepository.findByName(req.getPosition())
                .orElseThrow(() -> new RuntimeException("所属站点不存在"));
        courier.setStationId(station.getId());
        courier.setCurrentLongitude(station.getLongitude());
        courier.setCurrentLatitude(station.getLatitude());
        courier.setRating(BigDecimal.valueOf(3.0));
        return courierRepo.save(courier);
    }
}