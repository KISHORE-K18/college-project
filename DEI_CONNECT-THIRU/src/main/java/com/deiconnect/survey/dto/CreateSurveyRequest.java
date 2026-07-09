package com.deiconnect.survey.dto;

import com.deiconnect.survey.enums.SurveyType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;


public record CreateSurveyRequest(

        @NotBlank @Size(max = 200) String surveyName,

        @NotNull SurveyType surveyType,

        LocalDate launchDate,

        LocalDate closeDate,

        @Size(max = 200) String targetAudience,

        /** Defaults to true when omitted. */
        Boolean anonymised,

        @NotNull @Positive Integer minResponseThreshold,

        @Valid List<CreateQuestionRequest> questions
) {
}
