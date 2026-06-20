package com.example.lab1.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.entity.Notification;
import com.example.lab1.entity.TeamMember;
import com.example.lab1.entity.TeamRole;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.NotificationRepository;
import com.example.lab1.repository.TeamMemberRepository;
import com.example.lab1.service.impl.NotificationServiceImpl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class NotificationServiceImplTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private TeamMemberRepository teamMemberRepository;

    @InjectMocks
    private NotificationServiceImpl notificationService;

    @Test
    void notifyManagersOnMemberLeave_savesOwnerAndAdminNotificationsOnly() {
        long teamId = 10L;
        when(teamMemberRepository.findByTeamId(teamId))
                .thenReturn(
                        List.of(
                                member(teamId, 1L, TeamRole.OWNER),
                                member(teamId, 2L, TeamRole.ADMIN),
                                member(teamId, 3L, TeamRole.MEMBER),
                                member(teamId, 4L, TeamRole.ADMIN)));

        notificationService.notifyManagersOnMemberLeave(
                teamId, 4L, "left_admin", true, 2, 1);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, org.mockito.Mockito.times(2)).save(captor.capture());
        assertThat(captor.getAllValues())
                .extracting(Notification::getRecipientUserId)
                .containsExactly(1L, 2L);
        assertThat(captor.getAllValues())
                .allSatisfy(
                        notification -> {
                            assertEquals(teamId, notification.getTeamId());
                            assertEquals(
                                    NotificationServiceImpl.TYPE_MEMBER_LEFT_REASSIGN,
                                    notification.getType());
                            assertThat(notification.getMessage())
                                    .contains("left_admin", "已被移出团队", "2 个未完成任务", "1 个已完成任务");
                            assertThat(notification.getPayloadJson())
                                    .contains(
                                            "\"leftUserId\":4",
                                            "\"removedByOwner\":true",
                                            "\"unassignedCount\":2",
                                            "\"retainedDoneCount\":1");
                        });
    }

    @Test
    void listForUser_clampsLimitAndMapsVo() {
        Notification notification = new Notification();
        notification.setId(9L);
        notification.setRecipientUserId(1L);
        notification.setMessage("msg");
        notification.setType(NotificationServiceImpl.TYPE_MEMBER_LEFT_REASSIGN);
        when(notificationRepository.findByRecipientUserIdAndReadFalseOrderByCreatedAtDescIdDesc(
                        org.mockito.Mockito.eq(1L), any(Pageable.class)))
                .thenReturn(List.of(notification));

        var rows = notificationService.listForUser(1L, true, 500);

        assertThat(rows).hasSize(1);
        assertEquals(9L, rows.get(0).getId());
    }

    @Test
    void markRead_otherRecipient_treatedAsNotFound() {
        Notification notification = new Notification();
        notification.setId(9L);
        notification.setRecipientUserId(2L);
        when(notificationRepository.findById(9L)).thenReturn(Optional.of(notification));

        assertThatThrownBy(() -> notificationService.markRead(1L, 9L))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(ErrorCode.NOT_FOUND);
        verify(notificationRepository, never()).save(any(Notification.class));
    }

    private static TeamMember member(long teamId, long userId, TeamRole role) {
        TeamMember member = new TeamMember();
        member.setTeamId(teamId);
        member.setUserId(userId);
        member.setRole(role);
        return member;
    }
}
