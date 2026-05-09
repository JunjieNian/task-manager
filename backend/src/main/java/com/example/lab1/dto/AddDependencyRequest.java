package com.example.lab1.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import lombok.Getter;
import lombok.Setter;

/**
 * 添加任务依赖的请求体（个人 / 团队任务依赖共用）。
 * <p>
 * URL 中已携带「后继任务 ID」（{@code taskId} / {@code teamId}），
 * 此处只需声明前置任务 ID。
 */
@Getter
@Setter
public class AddDependencyRequest {

    /** 被依赖（前置）任务 ID */
    @NotNull(message = "前置任务 ID 不能为空")
    @Positive(message = "前置任务 ID 必须为正整数")
    private Long dependsOnTaskId;
}
