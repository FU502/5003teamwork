package com.example._003.service;

import java.nio.charset.StandardCharsets;

final class AccountInput {
    private AccountInput() {
    }

    static boolean validPassword(String password) {
        return password != null && !password.isBlank()
                && password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}
