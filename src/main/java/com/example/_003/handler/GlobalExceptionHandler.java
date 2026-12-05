package com.example._003.handler;

import com.example._003.common.Result;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.dao.PessimisticLockingFailureException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Result<Void>> handleRequestStatus(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode())
                .body(Result.error(e.getStatusCode().value(), e.getReason()));
    }

    @ExceptionHandler(PessimisticLockingFailureException.class)
    public ResponseEntity<Result<Void>> handleConcurrentUpdate() {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Result.error(409, "订单正在更新，请刷新后重试"));
    }

    // 1. 捕获所有 RuntimeException（业务异常，比如“密码错误”）
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<Result<Void>> handleRuntimeException(RuntimeException e) {
        Result<Void> result = Result.error(400, e.getMessage());
        // 返回 HTTP 400 Bad Request
        return new ResponseEntity<>(result, HttpStatus.BAD_REQUEST);
    }

    // 2. 捕获参数校验异常（比如 @RequestBody 传的 JSON 格式不对）
    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
    public ResponseEntity<Result<Void>> handleJsonException(Exception e) {
        e.printStackTrace();
        Result<Void> result = Result.error(400, "请求参数格式错误");
        return new ResponseEntity<>(result, HttpStatus.BAD_REQUEST);
    }

    // 3. 捕获其他所有未知异常（比如空指针、数据库报错）
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Void>> handleException(Exception e) {
        // 实际项目中，这里应该打印日志：log.error("系统异常", e);
        Result<Void> result = Result.error(500, "服务器内部错误，请联系管理员");
        // 返回 HTTP 500 Internal Server Error
        return new ResponseEntity<>(result, HttpStatus.INTERNAL_SERVER_ERROR);
    }
}