package com.deiconnect.survey.repository;

import com.deiconnect.survey.entity.InclusionSurvey;
import com.deiconnect.survey.entity.SurveyResponseSummary;
import com.deiconnect.survey.enums.SummaryScope;
import com.deiconnect.survey.enums.SummaryStatus;
import com.deiconnect.survey.enums.SurveyStatus;
import com.deiconnect.survey.enums.SurveyType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class SurveyResponseSummaryRepositoryTest {

    @Autowired
    private SurveyResponseSummaryRepository repository;

    @Autowired
    private TestEntityManager entityManager;

    private InclusionSurvey survey;

    @BeforeEach
    void setUp() {
        survey = InclusionSurvey.builder()
                .surveyName("Annual Inclusion Survey")
                .surveyType(SurveyType.ANNUAL)
                .anonymised(true)
                .minResponseThreshold(5)
                .status(SurveyStatus.ACTIVE)
                .build();
        entityManager.persist(survey);
    }

    @Test
    void shouldFindAveragePublishedInclusionIndex() {
        SurveyResponseSummary summary1 = SurveyResponseSummary.builder()
                .survey(survey)
                .scope(SummaryScope.DEPARTMENT)
                .scopeValue("GLOBAL")
                .respondentCount(20)
                .inclusionIndex(78.5)
                .status(SummaryStatus.PUBLISHED)
                .build();

        SurveyResponseSummary summary2 = SurveyResponseSummary.builder()
                .survey(survey)
                .scope(SummaryScope.DEPARTMENT)
                .scopeValue("HR")
                .respondentCount(10)
                .inclusionIndex(82.5)
                .status(SummaryStatus.PUBLISHED)
                .build();

        // Draft summary should not be counted in average of published
        SurveyResponseSummary summary3 = SurveyResponseSummary.builder()
                .survey(survey)
                .scope(SummaryScope.DEPARTMENT)
                .scopeValue("ENG")
                .respondentCount(15)
                .inclusionIndex(90.0)
                .status(SummaryStatus.COMPUTED)
                .build();

        entityManager.persist(summary1);
        entityManager.persist(summary2);
        entityManager.persist(summary3);
        entityManager.flush();
        entityManager.clear();

        Double avg = repository.avgPublishedInclusionIndex();
        assertThat(avg).isEqualTo(80.5); // Average of 78.5 and 82.5
    }
}
