package com.deiconnect.goal.repository;

import com.deiconnect.common.enums.Role;
import com.deiconnect.goal.entity.DEIGoal;
import com.deiconnect.goal.enums.GoalDimension;
import com.deiconnect.goal.enums.GoalStatus;
import com.deiconnect.iam.entity.User;
import com.deiconnect.iam.enums.UserStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class DEIGoalRepositoryTest {

    @Autowired
    private DEIGoalRepository repository;

    @Autowired
    private TestEntityManager entityManager;

    private User owner;

    @BeforeEach
    void setUp() {
        owner = User.builder()
                .employeeId("EMP001")
                .name("John Owner")
                .email("owner@deiconnect.com")
                .passwordHash("hash")
                .role(Role.EMPLOYEE)
                .status(UserStatus.ACTIVE)
                .build();
        entityManager.persist(owner);
    }

    @Test
    void shouldSearchGoalsByFilters() {
        DEIGoal goal1 = DEIGoal.builder()
                .goalName("Increase representation")
                .dimension(GoalDimension.GENDER)
                .baselineValue(20.0)
                .targetValue(30.0)
                .targetYear(2028)
                .owner(owner)
                .status(GoalStatus.ACTIVE)
                .build();

        DEIGoal goal2 = DEIGoal.builder()
                .goalName("Improve hiring")
                .dimension(GoalDimension.ETHNICITY)
                .baselineValue(10.0)
                .targetValue(15.0)
                .targetYear(2028)
                .owner(owner)
                .status(GoalStatus.OFF_TRACK)
                .build();

        entityManager.persist(goal1);
        entityManager.persist(goal2);

        Page<DEIGoal> page = repository.search(GoalDimension.GENDER, GoalStatus.ACTIVE, owner.getId(), PageRequest.of(0, 10));
        assertThat(page.getContent()).hasSize(1);
        assertThat(page.getContent().get(0).getGoalName()).isEqualTo("Increase representation");
    }
}
