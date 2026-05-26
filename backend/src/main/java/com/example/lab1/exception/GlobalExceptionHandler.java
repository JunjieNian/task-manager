package com.example.lab1.exception;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.common.Result;

import io.jsonwebtoken.JwtException;

import jakarta.validation.ConstraintViolationException;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.io.Serializable;
import java.util.LinkedHashMap;

/**
 * 统一异常处理器，将各类异常转换为 api.md 约定的 {@link Result} 格式。
 * <p>
 * Member A 已整合认证与 JWT 相关异常，确保所有响应结构一致。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 业务异常（由 BusinessException 抛出）。
     * <p>
     * HTTP 状态码与 {@code code} 对齐（见 {@link BusinessExceptionHttpStatusMapper}），响应体仍为统一 {@link Result}。
     */
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Result<Serializable>> handleBusiness(BusinessException ex) {
        HttpStatus status = BusinessExceptionHttpStatusMapper.toHttpStatus(ex.getCode());
        return ResponseEntity.status(status).body(Result.error(ex.getCode(), ex.getMessage()));
    }

    /**
     * 认证异常（如未登录、token 无效/过期）。
     * <p>
     * Spring Security 在认证失败时会抛出 AuthenticationException。
     */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<Result<Serializable>> handleAuthentication(AuthenticationException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Result.error(ErrorCode.UNAUTHORIZED, "未登录或登录状态已失效"));
    }

    /**
     * JWT 解析异常（token 格式错误、签名错误等）。
     */
    @ExceptionHandler(JwtException.class)
    public ResponseEntity<Result<Serializable>> handleJwt(JwtException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Result.error(ErrorCode.UNAUTHORIZED, "未登录或登录状态已失效"));
    }

    /**
     * 权限不足异常（已登录但访问了不属于自己的资源）。
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Result<Serializable>> handleAccessDenied(AccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Result.error(ErrorCode.FORBIDDEN, "无权限执行该操作"));
    }

    /**
     * 请求体 JSON 格式错误（如枚举值非法、字段类型不匹配）。
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Result<Serializable>> handleUnreadable(HttpMessageNotReadableException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Result.error(ErrorCode.PARAM_ERROR, "参数格式不正确"));
    }

    /**
     * {@code @Valid} 校验失败，返回字段级错误详情。
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Result<LinkedHashMap<String, String>>> handleValidation(MethodArgumentNotValidException ex) {
        LinkedHashMap<String, String> details = new LinkedHashMap<>();
        for (FieldError fe : ex.getBindingResult().getFieldErrors()) {
            details.put(fe.getField(), fe.getDefaultMessage());
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Result.error(ErrorCode.PARAM_ERROR, "参数校验失败", details));
    }

    /**
     * 方法参数校验失败（如 {@code @PathVariable @Positive}）。
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Result<LinkedHashMap<String, String>>> handleConstraintViolation(
            ConstraintViolationException ex) {
        LinkedHashMap<String, String> details = new LinkedHashMap<>();
        ex.getConstraintViolations()
                .forEach(
                        violation ->
                                details.put(
                                        violation.getPropertyPath().toString(),
                                        violation.getMessage()));
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Result.error(ErrorCode.PARAM_ERROR, "参数校验失败", details));
    }

    /**
     * Spring MVC 方法参数校验失败（如 {@code @PathVariable @Positive}）。
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<Result<LinkedHashMap<String, String>>> handleHandlerMethodValidation(
            HandlerMethodValidationException ex) {
        LinkedHashMap<String, String> details = new LinkedHashMap<>();
        ex.getAllValidationResults()
                .forEach(
                        result -> {
                            String parameterName = result.getMethodParameter().getParameterName();
                            result.getResolvableErrors()
                                    .forEach(
                                            error ->
                                                    details.put(
                                                            parameterName != null
                                                                    ? parameterName
                                                                    : result.getMethodParameter()
                                                                            .toString(),
                                                            error.getDefaultMessage()));
                        });
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Result.error(ErrorCode.PARAM_ERROR, "参数校验失败", details));
    }

    /**
     * 兜底异常处理，所有未被明确捕获的异常统一返回服务器内部错误。
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Serializable>> handleGeneric(Exception ex) {
        // 记录日志，便于排查
        // log.error("Unexpected error", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Result.error(ErrorCode.SERVER_ERROR, "服务器内部错误"));
    }
}
