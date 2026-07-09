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
import com.deiconnect.iam.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


@Service
@RequiredArgsConstructor
public class DEIGoalService {

    private final DEIGoalRepository goalRepository;
    private final UserRepository userRepository;
    private final GoalMapper goalMapper;
    private final AuditLogWriter auditLogWriter;

    @Transactional
    public GoalResponse create(CreateGoalRequest request) {
        requireUserExists(request.ownerId());
        DEIGoal goal = DEIGoal.builder()
                .goalName(request.goalName())
                .dimension(request.dimension())
                .targetGroup(request.targetGroup())
                .baselineValue(request.baselineValue())
                .targetValue(request.targetValue())
                .targetYear(request.targetYear())
                .owner(userRepository.getReferenceById(request.ownerId()))
                .status(GoalStatus.ACTIVE)
                .build();
        goal = goalRepository.save(goal);
        auditLogWriter.record("CREATE_GOAL", "DEIGoal", goal.getId());
        return goalMapper.toResponse(goal);
    }

    @Transactional
    public GoalResponse update(Long id, UpdateGoalRequest request) {
        DEIGoal goal = findOrThrow(id);
        requireUserExists(request.ownerId());
        goal.setGoalName(request.goalName());
        goal.setDimension(request.dimension());
        goal.setTargetGroup(request.targetGroup());
        goal.setBaselineValue(request.baselineValue());
        goal.setTargetValue(request.targetValue());
        goal.setTargetYear(request.targetYear());
        goal.setOwner(userRepository.getReferenceById(request.ownerId()));
        goal.setStatus(request.status());
        goal = goalRepository.save(goal);
        auditLogWriter.record("UPDATE_GOAL", "DEIGoal", goal.getId());
        return goalMapper.toResponse(goal);
    }

    @Transactional(readOnly = true)
    public GoalResponse getById(Long id) {
        return goalMapper.toResponse(findOrThrow(id));
    }

    @Transactional(readOnly = true)
    public Page<GoalResponse> search(GoalDimension dimension, GoalStatus status, Long ownerId,
                                     Pageable pageable) {
        return goalRepository.search(dimension, status, ownerId, pageable).map(goalMapper::toResponse);
    }

  

    public DEIGoal findOrThrow(Long id) {
        return goalRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("DEIGoal", id));
    }

    private void requireUserExists(Long ownerId) {
        if (!userRepository.existsById(ownerId)) {
            throw new ResourceNotFoundException("User", ownerId);
        }
    }
}
