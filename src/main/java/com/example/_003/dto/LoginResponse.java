package com.example._003.dto;

import lombok.Data;

@Data
public class LoginResponse {
    private Long UserID;
    private String token;
}
