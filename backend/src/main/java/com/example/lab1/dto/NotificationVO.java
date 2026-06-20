package com.example.lab1.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import com.example.lab1.entity.Notification;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 站内通知视图对象。
 * <p>
 * 由 {@code GET /api/notifications} 返回，字段命名与 {@link Notification} 对应。
 */
@Getter
@Setter
public class NotificationVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private Long recipientUserId;

    /** 关联团队，可为 null */
    private Long teamId;

    /** 通知类型语义 key */
    private String type;

    /** 面向用户的可读提示文案 */
    private String message;

    /** 附加结构化负载，原样透传给前端 */
    private String payloadJson;

    /** 是否已读 */
    private boolean read;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    public static NotificationVO fromEntity(Notification entity) {
        NotificationVO vo = new NotificationVO();
        vo.setId(entity.getId());
        vo.setRecipientUserId(entity.getRecipientUserId());
        vo.setTeamId(entity.getTeamId());
        vo.setType(entity.getType());
        vo.setMessage(entity.getMessage());
        vo.setPayloadJson(entity.getPayloadJson());
        vo.setRead(entity.isRead());
        vo.setCreatedAt(entity.getCreatedAt());
        return vo;
    }
}
