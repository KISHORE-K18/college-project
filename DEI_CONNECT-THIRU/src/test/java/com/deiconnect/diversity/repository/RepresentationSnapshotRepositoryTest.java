package com.deiconnect.diversity.repository;

import com.deiconnect.diversity.entity.RepresentationSnapshot;
import com.deiconnect.diversity.enums.DemographicDimension;
import com.deiconnect.diversity.enums.SnapshotStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class RepresentationSnapshotRepositoryTest {

    @Autowired
    private RepresentationSnapshotRepository repository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void shouldSearchSnapshotsByFilters() {
        RepresentationSnapshot s1 = RepresentationSnapshot.builder()
                .snapshotDate(LocalDate.now())
                .dimension(DemographicDimension.GENDER)
                .groupName("Male")
                .count(10)
                .percentage(50.0)
                .status(SnapshotStatus.PUBLISHED)
                .build();

        RepresentationSnapshot s2 = RepresentationSnapshot.builder()
                .snapshotDate(LocalDate.now())
                .dimension(DemographicDimension.ETHNICITY)
                .groupName("Asian")
                .count(5)
                .percentage(25.0)
                .status(SnapshotStatus.DRAFT)
                .build();

        entityManager.persist(s1);
        entityManager.persist(s2);

        Page<RepresentationSnapshot> page = repository.search(
                DemographicDimension.GENDER, null, null, SnapshotStatus.PUBLISHED, PageRequest.of(0, 10));

        assertThat(page.getContent()).hasSize(1);
        assertThat(page.getContent().get(0).getGroupName()).isEqualTo("Male");
    }
}
