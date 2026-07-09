package com.deiconnect.goal.service;

import com.deiconnect.common.audit.AuditLogWriter;
import com.deiconnect.common.exception.ResourceNotFoundException;
import com.deiconnect.goal.dto.CreateGoalRequest;
import com.deiconnect.goal.dto.GoalResponse;
import com.deiconnect.goal.dto.UpdateGoalRequest;
import com.deiconnect.goal.entity.DEIGoal;
import com.deiconnect.goal.enums.GoalDimension;
import com.deiconnect.goal.enums.GoalStatus;
import com.deiconnect.goal.mapper.GoalMapper;
import com.deiconnect.goal.repository.DEIGoalRepository;
import com.deiconnect.iam.entity.User;
import com.deiconnect.iam.repository.UserRepository;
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
class DEIGoalServiceTest {

    @Mock
    private DEIGoalRepository goalRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private GoalMapper goalMapper;

    @Mock
    private AuditLogWriter auditLogWriter;

    @InjectMocks
    private DEIGoalService service;

    @Test
    void shouldCreateGoalSuccessfully() {
        CreateGoalRequest request = new CreateGoalRequest(
                "Increase Gender diversity", GoalDimension.GENDER, "Female", 20.0, 30.0, 2028, 10L);

        when(userRepository.existsById(10L)).thenReturn(true);
        when(userRepository.getReferenceById(10L)).thenReturn(new User());

        DEIGoal saved = new DEIGoal();
        saved.setId(100L);
        when(goalRepository.save(any(DEIGoal.class))).thenReturn(saved);

        GoalResponse expected = new GoalResponse(100L, "Increase Gender diversity", GoalDimension.GENDER, "Female", 20.0, 30.0, 2028, 10L, GoalStatus.ACTIVE, null, null);
        when(goalMapper.toResponse(saved)).thenReturn(expected);

        GoalResponse actual = service.create(request);

        assertThat(actual).isEqualTo(expected);
        verify(auditLogWriter).record("CREATE_GOAL", "DEIGoal", 100L);
    }

    @Test
    void shouldThrowNotFoundWhenCreateWithNonExistentOwner() {
        CreateGoalRequest request = new CreateGoalRequest(
                "Increase Gender diversity", GoalDimension.GENDER, "Female", 20.0, 30.0, 2028, 10L);

        when(userRepository.existsById(10L)).thenReturn(false);

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void shouldUpdateGoalSuccessfully() {
        UpdateGoalRequest request = new UpdateGoalRequest(
                "Increase Gender diversity updated", GoalDimension.GENDER, "Female", 20.0, 35.0, 2028, 10L, GoalStatus.ACTIVE);

        DEIGoal existing = new DEIGoal();
        existing.setId(100L);

        when(goalRepository.findById(100L)).thenReturn(Optional.of(existing));
        when(userRepository.existsById(10L)).thenReturn(true);
        when(userRepository.getReferenceById(10L)).thenReturn(new User());
        when(goalRepository.save(existing)).thenReturn(existing);

        service.update(100L, request);

        assertThat(existing.getGoalName()).isEqualTo("Increase Gender diversity updated");
        assertThat(existing.getTargetValue()).isEqualTo(35.0);
        verify(auditLogWriter).record("UPDATE_GOAL", "DEIGoal", 100L);
    }

    @Test
    void shouldSearchGoals() {
        Pageable pageable = PageRequest.of(0, 10);
        DEIGoal goal = new DEIGoal();
        Page<DEIGoal> page = new PageImpl<>(List.of(goal));

        when(goalRepository.search(GoalDimension.GENDER, GoalStatus.ACTIVE, 10L, pageable)).thenReturn(page);

        service.search(GoalDimension.GENDER, GoalStatus.ACTIVE, 10L, pageable);

        verify(goalRepository).search(GoalDimension.GENDER, GoalStatus.ACTIVE, 10L, pageable);
    }
}
