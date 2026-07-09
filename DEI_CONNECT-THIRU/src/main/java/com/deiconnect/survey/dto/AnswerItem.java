package com.deiconnect.survey.dto;

import jakarta.validation.constraints.NotNull;


public record AnswerItem(

        @NotNull Long questionId,

        Integer numericValue,

        String textValue
) {
}
