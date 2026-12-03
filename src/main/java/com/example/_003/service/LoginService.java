package com.example._003.service;

import com.example._003.configure.AccountPrincipal;
import com.example._003.configure.AccountPrincipal.Role;
import com.example._003.dto.LoginResponse;
import com.example._003.entity.AppUser;
import com.example._003.entity.Rider;
import com.example._003.repository.AppUserRepository;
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
    private final RiderRepository riderRepo;
    private final AppUserRepository userRepo;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public LoginResponse userLogin(String phone, String password) {
        validateCredentials(phone, password);
        AppUser user = userRepo.findByPhone(phone.strip()).orElseThrow(this::invalidCredentials);
        return login(new AccountPrincipal(user.getId(), Role.USER), password, user.getPassword());
    }

    public LoginResponse riderLogin(String phone, String password) {
        validateCredentials(phone, password);
        Rider rider = riderRepo.findByPhone(phone.strip()).orElseThrow(this::invalidCredentials);
        return login(new AccountPrincipal(rider.getId(), Role.RIDER), password, rider.getPassword());
    }

    private LoginResponse login(AccountPrincipal account, String password, String hash) {
        if (hash == null || !passwordEncoder.matches(password, hash)) {
            throw invalidCredentials();
        }
        LoginResponse response = new LoginResponse();
        response.setUserID(account.id());
        response.setToken(jwtUtil.generateToken(account));
        return response;
    }

    private void validateCredentials(String phone, String password) {
        if (phone == null || phone.isBlank() || !AccountInput.validPassword(password)) {
            throw invalidCredentials();
        }
    }

    private ResponseStatusException invalidCredentials() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "手机号或密码错误");
    }
}
