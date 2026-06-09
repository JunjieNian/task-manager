package com.example.lab1.exception;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.TeamTaskRequest;

import io.jsonwebtoken.JwtException;

import jakarta.validation.Valid;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

import lombok.Getter;
import lombok.Setter;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;

/**
 * 仅用于 {@link GlobalExceptionHandler} 测试：主动抛出各类异常以验证 HTTP 状态与响应体。
 */
@RestController
@Validated
@RequestMapping("/__probe")
class ExceptionProbeController {

    @GetMapping("/business-forbidden")
    void businessForbidden() {
        throw new BusinessException(ErrorCode.NOT_TEAM_MEMBER, "probe");
    }

    @GetMapping("/business-not-found")
    void businessNotFound() {
        throw new BusinessException(ErrorCode.TEAM_TASK_NOT_FOUND, "probe");
    }

    @GetMapping("/business-lab1-not-found")
    void businessLab1NotFound() {
        throw new BusinessException(ErrorCode.NOT_FOUND, "probe");
    }

    @GetMapping("/business-bad-request")
    void businessBadRequest() {
        throw new BusinessException(ErrorCode.ASSIGNEE_NOT_TEAM_MEMBER, "probe");
    }

    @GetMapping("/business-conflict")
    void businessConflict() {
        throw new BusinessException(ErrorCode.ALREADY_MEMBER, "probe");
    }

    @GetMapping("/business-unknown-code")
    void businessUnknownCode() {
        throw new BusinessException(99999, "unknown business code");
    }

    @GetMapping("/auth")
    void authentication() {
        throw new BadCredentialsException("probe");
    }

    @GetMapping("/jwt")
    void jwt() {
        throw new JwtException("probe");
    }

    @GetMapping("/access-denied")
    void accessDenied() {
        throw new AccessDeniedException("probe");
    }

    @GetMapping("/generic")
    void generic() {
        throw new IllegalStateException(
                "GlobalExceptionHandler probe: simulated unexpected failure");
    }

    @GetMapping("/positive-path/{id}")
    void positivePath(@PathVariable @Positive(message = "id must be positive") long id) {
        // 仅用于触发 @PathVariable 约束校验
    }

    @GetMapping("/constraint-violation")
    void constraintViolation() {
        throw new ConstraintViolationException("probe", Set.of());
    }

    @PostMapping("/valid-body")
    void validBody(@Valid @RequestBody ProbeValidBody body) {
        // 仅用于触发校验；正常路径不应被测试调用
    }

    @PostMapping("/team-task-body")
    void teamTaskBody(@RequestBody TeamTaskRequest body) {
        // 非法 JSON 由 HttpMessageNotReadableException 处理
    }

    @Getter
    @Setter
    static class ProbeValidBody {
        @NotBlank(message = "title required")
        private String title;
    }
}
