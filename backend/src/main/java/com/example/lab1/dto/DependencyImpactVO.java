package com.example.lab1.dto;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;

/**
 * 删除任务时返回的「依赖关系受影响」摘要。
 * <p>
 * 由 {@code TaskService.deleteTask} / {@code TeamTaskService.deleteTask} 在删除前
 * 通过 {@code TaskDependencyService.removeAllRelations(taskId)} 收集，
 * 用于响应体提示「该任务删除后解除了 N 条依赖、影响 M 个后继任务」。
 */
@Getter
@Setter
public class DependencyImpactVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 被删除任务作为「后继」的边数（即此任务原本依赖的前置数） */
    private int removedAsSuccessor;

    /** 被删除任务作为「前置」的边数（即此任务原本被多少后继任务依赖） */
    private int removedAsPredecessor;

    /** 总解除依赖边数 = removedAsSuccessor + removedAsPredecessor */
    private int totalRemoved;

    public DependencyImpactVO() {
    }

    public DependencyImpactVO(int removedAsSuccessor, int removedAsPredecessor) {
        this.removedAsSuccessor = removedAsSuccessor;
        this.removedAsPredecessor = removedAsPredecessor;
        this.totalRemoved = removedAsSuccessor + removedAsPredecessor;
    }
}
