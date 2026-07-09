package com.deiconnect.diversity.dto;

import com.deiconnect.diversity.enums.ConsentStatus;
import com.deiconnect.diversity.enums.DisclosureStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;


public record DemographicProfileRequest(

        @Size(max = 80) String gender,

        @Size(max = 80) String ethnicity,

        DisclosureStatus disability,

        @Size(max = 80) String veteranStatus,

        @Size(max = 40) String ageGroup,

        DisclosureStatus sexualOrientation,

        @PastOrPresent LocalDate dataCollectedDate,

        @NotNull ConsentStatus consentStatus
) {
}
