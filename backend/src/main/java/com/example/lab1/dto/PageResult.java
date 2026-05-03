package com.example.lab1.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.util.List;

/**
 * 分页结果包装，字段名与 api.md §6.1 一致。
 *
 * @param <T> 列表元素类型，限定为可序列化类型，避免任意引用类型误入分页契约
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PageResult<T extends Serializable> implements Serializable {

    private static final long serialVersionUID = 1L;

    private List<T> list;
    private long total;
    private int page;
    private int pageSize;
}
