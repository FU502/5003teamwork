package com.example._003.service;
import com.example._003.dto.LoginResponse;
import com.example._003.configure.OrderActor.Role;
import com.example._003.entity.*;
import com.example._003.repository.*;
import com.example._003.utils.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class LoginService {

    private final DeliveryOrderRepository orderRepo;
    private final RiderRepository riderRepo;
    private final DispatchRecordRepository dispatchRepo;
    private final AppUserRepository userRepo;
    private final WarehouseRepository warehouseRepo;
    private final PasswordEncoder passwordEncoder; // 注入 Bean
    private final JwtUtil jwtUtil; // 注入 JwtUtil
    private final CourierRepository courierRepo;

    public LoginResponse userLogin(String phone, String password){
        AppUser appUser = userRepo.findByPhone(phone)
                .orElseThrow(()->new RuntimeException("用户不存在，请注册"));

        if(passwordEncoder.matches(password, appUser.getPassword())){
            // 验证成功，生成 Token
            LoginResponse loginResponse = new LoginResponse();
            loginResponse.setUserID(appUser.getId());
            loginResponse.setToken(jwtUtil.generateToken(appUser.getId(), Role.USER));
            return loginResponse;
        } else {
            throw new RuntimeException("密码错误，请重试");
        }
    }

    public LoginResponse riderLogin(String phone, String password) {
        Rider rider = riderRepo.findByPhone(phone)
                .orElseThrow(() -> new RuntimeException("手机号错误"));
        if (passwordEncoder.matches(password, rider.getPassword())) {
            // 验证成功，生成 Token
            LoginResponse loginResponse = new LoginResponse();
            loginResponse.setUserID(rider.getId());
            loginResponse.setToken(jwtUtil.generateToken(rider.getId(), Role.RIDER));
            return loginResponse;
        } else {
            throw new RuntimeException("密码错误");
        }
    }

    public LoginResponse courierLogin(String phone, String password) {
        Courier courier = courierRepo.findByPhone(phone)
                .orElseThrow(() -> new RuntimeException("快递员账号不存在，请先注册"));

        if (passwordEncoder.matches(password, courier.getPassword())) {
            // 验证成功，生成 Token
            LoginResponse loginResponse = new LoginResponse();
            loginResponse.setUserID(courier.getId());
            loginResponse.setToken(jwtUtil.generateToken(courier.getId(), Role.COURIER));
            return loginResponse;
        } else {
            throw new RuntimeException("密码错误，请重试");
        }
    }

}
