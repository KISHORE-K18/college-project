package com.deiconnect.erg.repository;

import com.deiconnect.common.enums.Role;
import com.deiconnect.erg.entity.ERG;
import com.deiconnect.erg.enums.ErgFocus;
import com.deiconnect.erg.enums.ErgStatus;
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
class ErgRepositoryTest {

    @Autowired
    private ErgRepository repository;

    @Autowired
    private TestEntityManager entityManager;

    private User leadUser;

    @BeforeEach
    void setUp() {
        leadUser = User.builder()
                .employeeId("EMP001")
                .name("John Lead")
                .email("lead@deiconnect.com")
                .passwordHash("hash")
                .role(Role.EMPLOYEE)
                .status(UserStatus.ACTIVE)
                .build();
        entityManager.persist(leadUser);
    }

    @Test
    void shouldSearchErgsByFilters() {
        ERG erg1 = ERG.builder()
                .ergName("Pride Group")
                .focus(ErgFocus.LGBTQ)
                .ergLead(leadUser)
                .memberCount(0)
                .status(ErgStatus.ACTIVE)
                .build();

        ERG erg2 = ERG.builder()
                .ergName("Veterans Alliance")
                .focus(ErgFocus.VETERANS)
                .ergLead(leadUser)
                .memberCount(0)
                .status(ErgStatus.INACTIVE)
                .build();

        entityManager.persist(erg1);
        entityManager.persist(erg2);

        Page<ERG> page = repository.search(ErgFocus.LGBTQ, ErgStatus.ACTIVE, PageRequest.of(0, 10));
        assertThat(page.getContent()).hasSize(1);
        assertThat(page.getContent().get(0).getErgName()).isEqualTo("Pride Group");
    }
}
