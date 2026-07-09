package com.deiconnect.diversity.repository;

import com.deiconnect.common.enums.Role;
import com.deiconnect.diversity.entity.DemographicProfile;
import com.deiconnect.diversity.enums.ConsentStatus;
import com.deiconnect.diversity.enums.DisclosureStatus;
import com.deiconnect.iam.entity.User;
import com.deiconnect.iam.enums.UserStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class DemographicProfileRepositoryTest {

    @Autowired
    private DemographicProfileRepository repository;

    @Autowired
    private TestEntityManager entityManager;

    private User employee1;
    private User employee2;
    private User employee3;

    @BeforeEach
    void setUp() {
        employee1 = User.builder()
                .employeeId("EMP001")
                .name("John Doe")
                .email("john@deiconnect.com")
                .passwordHash("hash")
                .role(Role.EMPLOYEE)
                .departmentId(10L)
                .gradeId(1L)
                .status(UserStatus.ACTIVE)
                .build();

        employee2 = User.builder()
                .employeeId("EMP002")
                .name("Jane Smith")
                .email("jane@deiconnect.com")
                .passwordHash("hash")
                .role(Role.EMPLOYEE)
                .departmentId(10L)
                .gradeId(2L)
                .status(UserStatus.ACTIVE)
                .build();

        employee3 = User.builder()
                .employeeId("EMP003")
                .name("Bob Johnson")
                .email("bob@deiconnect.com")
                .passwordHash("hash")
                .role(Role.EMPLOYEE)
                .departmentId(20L)
                .gradeId(1L)
                .status(UserStatus.ACTIVE)
                .build();

        entityManager.persist(employee1);
        entityManager.persist(employee2);
        entityManager.persist(employee3);
    }

    @Test
    void shouldFindProfileByEmployeeId() {
        DemographicProfile profile = DemographicProfile.builder()
                .employee(employee1)
                .employeeId(employee1.getEmployeeId())
                .consentStatus(ConsentStatus.CONSENTED)
                .build();
        entityManager.persist(profile);

        var found = repository.findByEmployee_Id(employee1.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getEmployeeId()).isEqualTo("EMP001");
    }

    @Test
    void shouldCheckExistsByEmployeeId() {
        DemographicProfile profile = DemographicProfile.builder()
                .employee(employee1)
                .employeeId(employee1.getEmployeeId())
                .consentStatus(ConsentStatus.CONSENTED)
                .build();
        entityManager.persist(profile);

        assertThat(repository.existsByEmployee_Id(employee1.getId())).isTrue();
        assertThat(repository.existsByEmployee_Id(employee2.getId())).isFalse();
    }

    @Test
    void shouldAggregateByGenderOnlyConsented() {
        DemographicProfile profile1 = DemographicProfile.builder()
                .employee(employee1)
                .employeeId(employee1.getEmployeeId())
                .gender("Male")
                .consentStatus(ConsentStatus.CONSENTED)
                .build();

        DemographicProfile profile2 = DemographicProfile.builder()
                .employee(employee2)
                .employeeId(employee2.getEmployeeId())
                .gender("Female")
                .consentStatus(ConsentStatus.CONSENTED)
                .build();

        // Non-consented profile should be ignored in aggregations
        DemographicProfile profile3 = DemographicProfile.builder()
                .employee(employee3)
                .employeeId(employee3.getEmployeeId())
                .gender("Male")
                .consentStatus(ConsentStatus.DECLINED)
                .build();

        entityManager.persist(profile1);
        entityManager.persist(profile2);
        entityManager.persist(profile3);

        List<Object[]> results = repository.aggregateByGender(null, null);
        assertThat(results).hasSize(2); // One Male, one Female
    }

    @Test
    void shouldAggregateByGenderFilteredByDepartment() {
        DemographicProfile profile1 = DemographicProfile.builder()
                .employee(employee1)
                .employeeId(employee1.getEmployeeId())
                .gender("Male")
                .consentStatus(ConsentStatus.CONSENTED)
                .build();

        DemographicProfile profile2 = DemographicProfile.builder()
                .employee(employee3) // Dept 20
                .employeeId(employee3.getEmployeeId())
                .gender("Female")
                .consentStatus(ConsentStatus.CONSENTED)
                .build();

        entityManager.persist(profile1);
        entityManager.persist(profile2);

        List<Object[]> results = repository.aggregateByGender(10L, null);
        assertThat(results).hasSize(1);
        assertThat(results.get(0)[0]).isEqualTo("Male");
        assertThat(results.get(0)[1]).isEqualTo(1L);
    }
}
