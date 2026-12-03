package com.example._003.configure;

import java.security.Principal;

public record AccountPrincipal(long id, Role role) implements Principal {
    public enum Role { USER, RIDER }

    public AccountPrincipal {
        if (id <= 0) {
            throw new IllegalArgumentException("Invalid account ID");
        }
    }

    @Override
    public String getName() {
        return role.name() + ":" + id;
    }
}
