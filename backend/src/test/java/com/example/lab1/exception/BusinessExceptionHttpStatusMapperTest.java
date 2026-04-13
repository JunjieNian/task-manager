package com.example.lab1.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.example.lab1.common.ErrorCode;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/**
 * {@link BusinessExceptionHttpStatusMapper} 与 {@link ErrorCode} 全表对齐（E3），避免联调时 HTTP 与 body 不一致。
 */
class BusinessExceptionHttpStatusMapperTest {

    @Test
    void lab1CoreCodes_mapToCanonicalHttpStatus() {
        assertEquals(HttpStatus.BAD_REQUEST, BusinessExceptionHttpStatusMapper.toHttpStatus(ErrorCode.PARAM_ERROR));
        assertEquals(HttpStatus.UNAUTHORIZED, BusinessExceptionHttpStatusMapper.toHttpStatus(ErrorCode.UNAUTHORIZED));
        assertEquals(HttpStatus.FORBIDDEN, BusinessExceptionHttpStatusMapper.toHttpStatus(ErrorCode.FORBIDDEN));
        assertEquals(HttpStatus.NOT_FOUND, BusinessExceptionHttpStatusMapper.toHttpStatus(ErrorCode.NOT_FOUND));
        assertEquals(HttpStatus.CONFLICT, BusinessExceptionHttpStatusMapper.toHttpStatus(ErrorCode.CONFLICT));
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, BusinessExceptionHttpStatusMapper.toHttpStatus(ErrorCode.SERVER_ERROR));
    }

    @Test
    void lab2PermissionCodes_mapTo403() {
        assertEquals(HttpStatus.FORBIDDEN, BusinessExceptionHttpStatusMapper.toHttpStatus(ErrorCode.NOT_TEAM_MEMBER));
        assertEquals(HttpStatus.FORBIDDEN, BusinessExceptionHttpStatusMapper.toHttpStatus(ErrorCode.REQUIRE_ADMIN));
        assertEquals(HttpStatus.FORBIDDEN, BusinessExceptionHttpStatusMapper.toHttpStatus(ErrorCode.REQUIRE_OWNER));
        assertEquals(HttpStatus.FORBIDDEN, BusinessExceptionHttpStatusMapper.toHttpStatus(ErrorCode.NOT_TASK_ASSIGNEE));
    }

    @Test
    void lab2NotFoundCodes_mapTo404() {
        assertEquals(HttpStatus.NOT_FOUND, BusinessExceptionHttpStatusMapper.toHttpStatus(ErrorCode.TEAM_NOT_FOUND));
        assertEquals(HttpStatus.NOT_FOUND, BusinessExceptionHttpStatusMapper.toHttpStatus(ErrorCode.TEAM_TASK_NOT_FOUND));
    }

    @Test
    void assigneeNotInTeam_mapsTo400() {
        assertEquals(
                HttpStatus.BAD_REQUEST,
                BusinessExceptionHttpStatusMapper.toHttpStatus(ErrorCode.ASSIGNEE_NOT_TEAM_MEMBER));
    }

    @Test
    void alreadyMember_mapsTo409() {
        assertEquals(HttpStatus.CONFLICT, BusinessExceptionHttpStatusMapper.toHttpStatus(ErrorCode.ALREADY_MEMBER));
    }

    @Test
    void unknownCode_defaultsToBadRequest() {
        assertEquals(HttpStatus.BAD_REQUEST, BusinessExceptionHttpStatusMapper.toHttpStatus(-1));
        assertEquals(HttpStatus.BAD_REQUEST, BusinessExceptionHttpStatusMapper.toHttpStatus(60123));
    }
}
