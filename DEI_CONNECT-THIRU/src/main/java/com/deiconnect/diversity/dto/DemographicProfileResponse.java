package com.deiconnect.diversity.dto;

import com.deiconnect.diversity.enums.ConsentStatus;
import com.deiconnect.diversity.enums.DisclosureStatus;

import java.time.Instant;
import java.time.LocalDate;


public record DemographicProfileResponse(
        Long profileId,
        String employeeId,
        String gender,
        String ethnicity,
        DisclosureStatus disability,
        String veteranStatus,
        String ageGroup,
        DisclosureStatus sexualOrientation,
        LocalDate dataCollectedDate,
        ConsentStatus consentStatus,
        Instant createdDate,
        Instant lastModifiedDate
) {
}
