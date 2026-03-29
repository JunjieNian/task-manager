package com.example.lab1.exception;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.common.Result;
import java.util.HashMap;
import java.util.Map;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 将异常统一转换为 api.md 约定的 {@link Result} 结构。
 * <p>
 * Member A 合并 JWT 与认证相关异常时，可在此类中追加 {@code @ExceptionHandler}，避免重复定义多个 Advice。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusiness(BusinessException ex) {
        return Result.error(ex.getCode(), ex.getMessage());
    }

    /**
     * 请求体 JSON 无法反序列化（如枚举值非法）时返回参数错误。
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public Result<Void> handleUnreadable(HttpMessageNotReadableException ex) {
        return Result.error(ErrorCode.PARAM_ERROR, "参数格式不正确");
    }

    /**
     * {@code @Valid} 校验失败，返回字段级说明，对应 api.md 40000 示例。
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Map<String, String>> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> details = new HashMap<>();
        for (FieldError fe : ex.getBindingResult().getFieldErrors()) {
            details.put(fe.getField(), fe.getDefaultMessage());
        }
        return Result.error(ErrorCode.PARAM_ERROR, "参数校验失败", details);
    }
}
