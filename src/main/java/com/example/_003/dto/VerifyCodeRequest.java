package com.example._003.dto;

import lombok.Data;

@Data
public class VerifyCodeRequest {
    private Long orderId;
    private Long riderId;
    private String verifyCode;
}
