package com.deiconnect.diversity.dto;

import com.deiconnect.diversity.enums.DemographicDimension;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;

import java.time.LocalDate;


public record GenerateSnapshotRequest(

        @NotNull @PastOrPresent LocalDate snapshotDate,

        Long departmentId,

        Long gradeId,

        @NotNull DemographicDimension dimension
) {
}
