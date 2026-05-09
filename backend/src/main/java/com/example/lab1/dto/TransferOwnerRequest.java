package com.example.lab1.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import lombok.Getter;
import lombok.Setter;

/**
 * Owner 转让请求体。
 * <p>
 * 目标用户必须是该团队的 Admin，且不能是当前 Owner 自己；校验在 Service 层完成。
 */
@Getter
@Setter
public class TransferOwnerRequest {

    /** 接受所有权的目标用户 ID（必须是该团队当前 Admin） */
    @NotNull(message = "新 Owner 用户 ID 不能为空")
    @Positive(message = "新 Owner 用户 ID 必须为正整数")
    private Long newOwnerUserId;
}
