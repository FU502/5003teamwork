package com.example._003.configure;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public record OrderActor(long id, Role role) {
    public enum Role { USER, RIDER, COURIER }

    public long require(Role expected) {
        if (role != expected) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "当前账号角色不能执行该操作");
        }
        return id;
    }

    public long requireOwner(Role expected, long requestedId) {
        if (require(expected) != requestedId) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "只能操作自己的账号");
        }
        return id;
    }
}
