package com.deiconnect.goal.service;

import com.deiconnect.common.audit.AuditLogWriter;
import com.deiconnect.common.exception.ConflictException;
import com.deiconnect.common.exception.ForbiddenOperationException;
import com.deiconnect.common.exception.ResourceNotFoundException;
import com.deiconnect.goal.dto.CreateProgressRequest;
import com.deiconnect.goal.dto.ProgressResponse;
import com.deiconnect.goal.dto.UpdateProgressRequest;
import com.deiconnect.goal.entity.DEIGoal;
import com.deiconnect.goal.entity.GoalProgressEntry;
import com.deiconnect.goal.enums.ProgressStatus;
import com.deiconnect.goal.enums.ProgressTrend;
import com.deiconnect.goal.mapper.GoalProgressMapper;
import com.deiconnect.goal.repository.GoalProgressEntryRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GoalProgressServiceTest {

    @Mock
    private GoalProgressEntryRepository progressRepository;

    @Mock
    private DEIGoalService goalService;

    @Mock
    private GoalProgressMapper progressMapper;

    @Mock
    private AuditLogWriter auditLogWriter;

    @InjectMocks
    private GoalProgressService service;

    @Test
    void shouldCreateProgressSuccessfully() {
        CreateProgressRequest request = new CreateProgressRequest("Q1 2026", 25.0, "Doing great");

        DEIGoal goal = new DEIGoal();
        goal.setId(100L);
        goal.setBaselineValue(20.0);
        goal.setTargetValue(30.0);

        when(goalService.findOrThrow(100L)).thenReturn(goal);
        when(progressRepository.findFirstByGoal_IdOrderByIdDesc(100L)).thenReturn(Optional.empty());

        GoalProgressEntry saved = new GoalProgressEntry();
        saved.setId(500L);
        when(progressRepository.save(any(GoalProgressEntry.class))).thenReturn(saved);

        ProgressResponse expected = new ProgressResponse(500L, 100L, "Q1 2026", 25.0, 5.0, ProgressTrend.STATIC, "Doing great", ProgressStatus.DRAFT, null, null);
        when(progressMapper.toResponse(saved)).thenReturn(expected);

        ProgressResponse actual = service.create(100L, request);

        assertThat(actual).isEqualTo(expected);
        verify(auditLogWriter).record("CREATE_PROGRESS", "GoalProgressEntry", 500L);
    }

    @Test
    void shouldUpdateProgressSuccessfully() {
        UpdateProgressRequest request = new UpdateProgressRequest("Q2 2026", 28.0, "Almost there");

        DEIGoal goal = new DEIGoal();
        goal.setId(100L);
        goal.setBaselineValue(20.0);
        goal.setTargetValue(30.0);

        GoalProgressEntry existing = new GoalProgressEntry();
        existing.setId(500L);
        existing.setGoal(goal);
        existing.setStatus(ProgressStatus.DRAFT);

        when(progressRepository.findById(500L)).thenReturn(Optional.of(existing));
        when(progressRepository.findFirstByGoal_IdAndIdLessThanOrderByIdDesc(100L, 500L)).thenReturn(Optional.empty());
        when(progressRepository.save(existing)).thenReturn(existing);

        service.update(100L, 500L, request);

        assertThat(existing.getActualValue()).isEqualTo(28.0);
        verify(auditLogWriter).record("UPDATE_PROGRESS", "GoalProgressEntry", 500L);
    }

    @Test
    void shouldThrowConflictWhenUpdatingConfirmedProgress() {
        UpdateProgressRequest request = new UpdateProgressRequest("Q2 2026", 28.0, "Almost there");

        DEIGoal goal = new DEIGoal();
        goal.setId(100L);

        GoalProgressEntry existing = new GoalProgressEntry();
        existing.setId(500L);
        existing.setGoal(goal);
        existing.setStatus(ProgressStatus.CONFIRMED); // Confirmed is immutable

        when(progressRepository.findById(500L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.update(100L, 500L, request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("immutable");
    }

    @Test
    void shouldConfirmProgressSuccessfully() {
        DEIGoal goal = new DEIGoal();
        goal.setId(100L);

        GoalProgressEntry existing = new GoalProgressEntry();
        existing.setId(500L);
        existing.setGoal(goal);
        existing.setStatus(ProgressStatus.DRAFT);

        when(progressRepository.findById(500L)).thenReturn(Optional.of(existing));
        when(progressRepository.save(existing)).thenReturn(existing);

        service.confirm(100L, 500L);

        assertThat(existing.getStatus()).isEqualTo(ProgressStatus.CONFIRMED);
        verify(auditLogWriter).record("CONFIRM_PROGRESS", "GoalProgressEntry", 500L);
    }
}
