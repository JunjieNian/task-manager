package com.example.lab1.dto;

import com.example.lab1.entity.User;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;

/**
 * 用户视图对象，对应 api.md §4.1。
 * 不包含敏感信息，仅暴露 id 和 username。
 */
@Getter
@Setter
public class UserVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String username;

    /**
     * 从实体转换。
     *
     * @param user 用户实体
     * @return 视图对象
     */
    public static UserVO fromEntity(User user) {
        UserVO vo = new UserVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        return vo;
    }
}