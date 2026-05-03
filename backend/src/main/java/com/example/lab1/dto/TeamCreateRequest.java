package com.example.lab1.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.Setter;

/**
 * 创建团队的请求体。
 */
@Getter
@Setter
public class TeamCreateRequest {

    @NotBlank(message = "团队名称不能为空")
    @Size(max = 100, message = "团队名称不能超过 100 字符")
    private String name;
}
