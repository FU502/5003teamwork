package com.example._003.service;

import com.example._003.configure.OrderActor.Role;
import com.example._003.dto.LoginResponse;
import com.example._003.repository.AppUserRepository;
import com.example._003.repository.CourierRepository;
import com.example._003.repository.RiderRepository;
import com.example._003.utils.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class LoginService {
    private final AppUserRepository userRepo;
    private final RiderRepository riderRepo;
    private final CourierRepository courierRepo;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public LoginResponse userLogin(String phone, String password) {
        var user = userRepo.findByPhone(loginPhone(phone, password)).orElseThrow(this::invalidCredentials);
        return login(user.getId(), Role.USER, password, user.getPassword());
    }

    public LoginResponse riderLogin(String phone, String password) {
        var rider = riderRepo.findByPhone(loginPhone(phone, password)).orElseThrow(this::invalidCredentials);
        return login(rider.getId(), Role.RIDER, password, rider.getPassword());
    }

    public LoginResponse courierLogin(String phone, String password) {
        var courier = courierRepo.findByPhone(loginPhone(phone, password)).orElseThrow(this::invalidCredentials);
        return login(courier.getId(), Role.COURIER, password, courier.getPassword());
    }

    private String loginPhone(String phone, String password) {
        if (phone == null || phone.isBlank() || !AccountInput.validPassword(password)) {
            throw invalidCredentials();
        }
        return phone.strip();
    }

    private LoginResponse login(long id, Role role, String password, String hash) {
        if (hash == null || !passwordEncoder.matches(password, hash)) {
            throw invalidCredentials();
        }
        LoginResponse result = new LoginResponse();
        result.setUserID(id);
        result.setToken(jwtUtil.generateToken(id, role));
        return result;
    }

    private ResponseStatusException invalidCredentials() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "手机号或密码错误");
    }
}
