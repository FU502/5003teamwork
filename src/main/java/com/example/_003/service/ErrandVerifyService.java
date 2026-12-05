package com.example._003.service;

import org.springframework.stereotype.Service;

import java.security.SecureRandom;

@Service
public class ErrandVerifyService {

    private static final SecureRandom RANDOM = new SecureRandom();

    public String generateVerifyCode() {
        return String.format("%04d", RANDOM.nextInt(10000));
    }

    public void validateCode(String expected, String input) {
        if (input == null || !input.matches("\\d{4}")) {
            throw new IllegalArgumentException("核销码必须为4位数字");
        }
        if (!input.equals(expected)) {
            throw new IllegalArgumentException("核销码错误");
        }
    }
}
