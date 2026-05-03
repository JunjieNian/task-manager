package com.example.lab1.dto;

import com.example.lab1.entity.TeamMember;
import com.example.lab1.entity.TeamRole;

import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 团队成员视图，包含角色与加入时间。
 * <p>
 * {@code username} 字段需由 Service 层额外查询 {@code UserRepository} 后填充，
 * Repository 层只有 {@code userId}。
 */
@Getter
@Setter
public class TeamMemberVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long userId;

    /** 由 Service 层补全，此处初始化为 null */
    private String username;

    private TeamRole role;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime joinedAt;

    /**
     * 从实体转换（{@code username} 需由 Service 额外填充）。
     */
    public static TeamMemberVO fromEntity(TeamMember entity) {
        TeamMemberVO vo = new TeamMemberVO();
        vo.setUserId(entity.getUserId());
        vo.setRole(entity.getRole());
        vo.setJoinedAt(entity.getJoinedAt());
        return vo;
    }
}
