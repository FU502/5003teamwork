package com.example._003.service;

import com.example._003.dto.RegisterRequest;
import com.example._003.entity.AppUser;
import com.example._003.entity.Courier;
import com.example._003.entity.Rider;
import com.example._003.entity.Warehouse;
import com.example._003.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class RegisterService {

    private final AppUserRepository userRepo;
    private final RiderRepository riderRepo;
    private final PasswordEncoder passwordEncoder;
    private final WarehouseRepository warehouseRepository;
    private final CourierRepository courierRepo;

    /** 用户注册 */
    public AppUser registerUser(RegisterRequest req) {
        String phone = validateRegistration(req);
        if (userRepo.existsByPhone(phone)) {
            throw duplicatePhone();
        }
        AppUser user = new AppUser();
        user.setPhone(phone);
        user.setPassword(passwordEncoder.encode(req.getPassword())); // 加密存储
        user.setNickname(req.getName());
        user.setCreatedAt(LocalDateTime.now());
        try {
            return userRepo.save(user);
        } catch (DataIntegrityViolationException failure) {
            if (userRepo.existsByPhone(phone)) {
                throw duplicatePhone();
            }
            throw failure;
        }
    }

    /** 骑手注册 */
    public Rider registerRider(RegisterRequest req) {
        String phone = validateRegistration(req);
        if (riderRepo.existsByPhone(phone)) {
            throw duplicatePhone();
        }
        Rider rider = new Rider();
        rider.setPhone(phone);
        rider.setPassword(passwordEncoder.encode(req.getPassword())); // 加密存储
        rider.setName(req.getName());
        rider.setStatus("free");
        rider.setCreatedAt(LocalDateTime.now());
        if (req.getPosition() == null || req.getPosition().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择注册仓库");
        }
        Warehouse warehouse = warehouseRepository.findByName(req.getPosition().strip())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "无注册地点"));
        rider.setPositionId(warehouse.getId());
        rider.setRating(BigDecimal.valueOf(3.0));//评分
        try {
            return riderRepo.save(rider);
        } catch (DataIntegrityViolationException failure) {
            if (riderRepo.existsByPhone(phone)) {
                throw duplicatePhone();
            }
            throw failure;
        }
    }

    private String validateRegistration(RegisterRequest req) {
        String phone = req.getPhone() == null ? "" : req.getPhone().strip();
        if (!phone.matches("[+]?[0-9]{6,19}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请输入有效手机号");
        }
        if (!AccountInput.validPassword(req.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "密码不能为空且不能超过 72 字节");
        }
        if (req.getName() != null && req.getName().length() > 50) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "名称不能超过 50 个字符");
        }
        return phone;
    }

    private ResponseStatusException duplicatePhone() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "该手机号已注册");
    }

    /** 快递员注册（末端配送员） */
    public Courier registerCourier(RegisterRequest req) {
        String phone = validateRegistration(req);
        if (courierRepo.existsByPhone(phone)) {
            throw duplicatePhone();
        }
        if (req.getPosition() == null || req.getPosition().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择注册仓库");
        }
        var station = warehouseRepository.findByName(req.getPosition().strip())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "所属站点不存在"));
        Courier courier = new Courier();
        courier.setPhone(phone);
        courier.setPassword(passwordEncoder.encode(req.getPassword()));
        courier.setName(req.getName());
        courier.setStatus("free");
        courier.setCreatedAt(LocalDateTime.now());

        // 所属站点
        courier.setStationId(station.getId());
        courier.setCurrentLongitude(station.getLongitude());
        courier.setCurrentLatitude(station.getLatitude());
        courier.setRating(BigDecimal.valueOf(3.0));
        try {
            return courierRepo.save(courier);
        } catch (DataIntegrityViolationException failure) {
            if (courierRepo.existsByPhone(phone)) {
                throw duplicatePhone();
            }
            throw failure;
        }
    }
}
