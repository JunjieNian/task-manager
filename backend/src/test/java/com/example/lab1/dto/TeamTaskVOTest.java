package com.example.lab1.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.example.lab1.entity.TeamTask;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

/** {@link TeamTaskVO#fromEntity} 映射行为，覆盖可空字段避免回归。 */
class TeamTaskVOTest {

    @Test
    void fromEntity_mapsNullAssigneeAndDescription() {
        LocalDateTime due = LocalDateTime.of(2026, 7, 1, 9, 0, 0);
        LocalDateTime created = LocalDateTime.of(2026, 6, 1, 8, 0, 0);
        LocalDateTime updated = LocalDateTime.of(2026, 6, 2, 8, 0, 0);

        TeamTask entity = new TeamTask();
        entity.setId(42L);
        entity.setTeamId(100L);
        entity.setCreatorId(1L);
        entity.setAssigneeId(null);
        entity.setTitle("未指派");
        entity.setDescription(null);
        entity.setStatus(TeamTask.Status.IN_PROGRESS);
        entity.setPriority(TeamTask.Priority.HIGH);
        entity.setDueAt(due);
        entity.setCreatedAt(created);
        entity.setUpdatedAt(updated);

        TeamTaskVO vo = TeamTaskVO.fromEntity(entity);

        assertEquals(42L, vo.getId());
        assertEquals(100L, vo.getTeamId());
        assertNull(vo.getAssigneeId());
        assertNull(vo.getCreatorName());
        assertNull(vo.getAssigneeName());
        assertNull(vo.getDescription());
        assertEquals(TeamTask.Status.IN_PROGRESS, vo.getStatus());
        assertEquals(due, vo.getDueAt());
    }

    /** E2：fromEntity 不推断展示名；由 Service 填充后再序列化给前端。 */
    @Test
    void fromEntity_clearsDisplayNamesEvenWhenAssigneePresent() {
        TeamTask entity = new TeamTask();
        entity.setId(1L);
        entity.setTeamId(2L);
        entity.setCreatorId(3L);
        entity.setAssigneeId(4L);
        entity.setTitle("t");
        entity.setDescription("d");
        entity.setStatus(TeamTask.Status.TODO);
        entity.setPriority(TeamTask.Priority.MEDIUM);
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 12, 0);
        entity.setDueAt(t);
        entity.setCreatedAt(t);
        entity.setUpdatedAt(t);

        TeamTaskVO vo = TeamTaskVO.fromEntity(entity);

        assertEquals(3L, vo.getCreatorId());
        assertEquals(4L, vo.getAssigneeId());
        assertNull(vo.getCreatorName());
        assertNull(vo.getAssigneeName());
    }
}
