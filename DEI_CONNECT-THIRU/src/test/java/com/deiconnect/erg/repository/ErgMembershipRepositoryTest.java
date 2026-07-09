package com.deiconnect.erg.repository;

import com.deiconnect.common.enums.Role;
import com.deiconnect.erg.entity.ERG;
import com.deiconnect.erg.entity.ERGMembership;
import com.deiconnect.erg.enums.ErgFocus;
import com.deiconnect.erg.enums.ErgStatus;
import com.deiconnect.erg.enums.MembershipRole;
import com.deiconnect.erg.enums.MembershipStatus;
import com.deiconnect.iam.entity.User;
import com.deiconnect.iam.enums.UserStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class ErgMembershipRepositoryTest {

    @Autowired
    private ErgMembershipRepository repository;

    @Autowired
    private TestEntityManager entityManager;

    private User employee;
    private ERG erg;

    @BeforeEach
    void setUp() {
        employee = User.builder()
                .employeeId("EMP001")
                .name("John Doe")
                .email("john@example.com")
                .passwordHash("pass")
                .role(Role.EMPLOYEE)
                .status(UserStatus.ACTIVE)
                .build();
        entityManager.persist(employee);

        erg = ERG.builder()
                .ergName("Pride Group")
                .focus(ErgFocus.LGBTQ)
                .ergLead(employee)
                .memberCount(0)
                .status(ErgStatus.ACTIVE)
                .build();
        entityManager.persist(erg);
    }

    @Test
    void shouldFindMembershipByErgIdAndEmployeeId() {
        ERGMembership membership = ERGMembership.builder()
                .erg(erg)
                .employee(employee)
                .employeeId(employee.getEmployeeId())
                .role(MembershipRole.MEMBER)
                .status(MembershipStatus.ACTIVE)
                .build();
        entityManager.persist(membership);

        Optional<ERGMembership> found = repository.findByErg_IdAndEmployee_Id(erg.getId(), employee.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getEmployeeId()).isEqualTo("EMP001");
    }

    @Test
    void shouldCountDistinctActiveMembers() {
        ERGMembership m1 = ERGMembership.builder()
                .erg(erg)
                .employee(employee)
                .employeeId(employee.getEmployeeId())
                .role(MembershipRole.MEMBER)
                .status(MembershipStatus.ACTIVE)
                .build();

        User employee2 = User.builder()
                .employeeId("EMP002")
                .name("Jane Smith")
                .email("jane@example.com")
                .passwordHash("pass")
                .role(Role.EMPLOYEE)
                .status(UserStatus.ACTIVE)
                .build();
        entityManager.persist(employee2);

        ERGMembership m2 = ERGMembership.builder()
                .erg(erg)
                .employee(employee2)
                .employeeId(employee2.getEmployeeId())
                .role(MembershipRole.MEMBER)
                .status(MembershipStatus.ACTIVE)
                .build();

        entityManager.persist(m1);
        entityManager.persist(m2);

        long activeCount = repository.countDistinctActiveMembers();
        assertThat(activeCount).isEqualTo(2);
    }
}
