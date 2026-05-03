package com.example.lab1.dto;

import com.example.lab1.entity.Team;
import com.example.lab1.entity.TeamRole;

import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 团队视图，返回给前端，不暴露内部实现字段。
 */
@Getter
@Setter
public class TeamVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String name;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    /** 当前请求用户在该团队中的角色，前端据此控制按钮显隐 */
    private TeamRole currentUserRole;

    /** 团队成员数 */
    private Integer memberCount;

    /** 团队任务数 */
    private Integer taskCount;

    /**
     * 从实体转换为视图对象（不含角色，需调用方额外设置 {@code currentUserRole}）。
     *
     * @param entity 持久化实体，非 {@code null}
     * @return 视图对象
     */
    public static TeamVO fromEntity(Team entity) {
        TeamVO vo = new TeamVO();
        vo.setId(entity.getId());
        vo.setName(entity.getName());
        vo.setCreatedAt(entity.getCreatedAt());
        return vo;
    }
}
