package com.example.lab1.common;

import lombok.Data;

import java.io.Serializable;

/**
 * 统一响应体，对应 api.md 2.5 节定义的格式：
 * { "code": 0, "message": "success", "data": {} }
 *
 * @param <T> {@code data} 负载类型，限定为可序列化类型，与 JSON 响应及契约一致
 */
@Data
public class Result<T extends Serializable> implements Serializable {

    private static final long serialVersionUID = 1L;

    private int code;
    private String message;
    private T data;

    /**
     * 构造成功响应，消息固定为 {@code success}。
     *
     * @param data 业务数据，可为 {@code null}
     * @param <T>  数据类型
     * @return {@code code} 为成功码的响应体
     */
    public static <T extends Serializable> Result<T> success(T data) {
        Result<T> r = new Result<>();
        r.code = ErrorCode.SUCCESS;
        r.message = "success";
        r.data = data;
        return r;
    }

    /**
     * 构造成功响应并指定提示文案。
     *
     * @param message 对外展示的消息
     * @param data    业务数据，可为 {@code null}
     * @param <T>     数据类型
     * @return {@code code} 为成功码的响应体
     */
    public static <T extends Serializable> Result<T> success(String message, T data) {
        Result<T> r = new Result<>();
        r.code = ErrorCode.SUCCESS;
        r.message = message;
        r.data = data;
        return r;
    }

    /**
     * 无 {@code data} 负载的成功响应（如登出、仅返回成功文案的更新/删除），JSON 中 {@code data} 为 null。
     *
     * @param message 对外展示的消息
     * @return 成功响应体，{@code data} 为 {@code null}
     */
    public static Result<Serializable> successWithoutData(String message) {
        Result<Serializable> r = new Result<>();
        r.code = ErrorCode.SUCCESS;
        r.message = message;
        r.data = null;
        return r;
    }

    /**
     * 构造失败响应，不含 {@code data} 字段语义上的有效负载。
     *
     * @param code    业务错误码，参见 {@link ErrorCode}
     * @param message 错误说明
     * @param <T>     声明用的泛型占位
     * @return 错误响应体
     */
    public static <T extends Serializable> Result<T> error(int code, String message) {
        Result<T> r = new Result<>();
        r.code = code;
        r.message = message;
        r.data = null;
        return r;
    }

    /**
     * 构造失败响应并携带结构化 {@code data}（如字段级校验错误），对应 api.md 中 40000 等场景。
     *
     * @param code    业务错误码
     * @param message 错误说明
     * @param data    附加数据，可为 {@code null}
     * @param <T>     数据类型
     * @return 错误响应体
     */
    public static <T extends Serializable> Result<T> error(int code, String message, T data) {
        Result<T> r = new Result<>();
        r.code = code;
        r.message = message;
        r.data = data;
        return r;
    }
}
