package com.deiconnect.diversity.entity;

import com.deiconnect.common.entity.BaseAuditEntity;
import com.deiconnect.diversity.enums.ConsentStatus;
import com.deiconnect.diversity.enums.DisclosureStatus;
import com.deiconnect.iam.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/**
 * Voluntary self-identification data (spec 4.2 {@code DemographicProfile}). Highly sensitive:
 * accessible only by its owning employee (guardrail E/F); aggregated views go through
 * {@code RepresentationSnapshot}. One profile per employee ({@code @OneToOne}, unique FK).
 *
 * <p>Free-text dimensions (gender, ethnicity, veteranStatus, ageGroup) are modelled as strings to
 * support the spec's "configurable demographic dimensions" without HRIS coupling. Disclosure-style
 * dimensions use {@link DisclosureStatus}.
 */
@Entity
@Table(name = "demographic_profile", uniqueConstraints = {
        @UniqueConstraint(name = "uk_demographic_profile_employee", columnNames = "employee_user_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(onlyExplicitlyIncluded = true, callSuper = false)
public class DemographicProfile extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    private Long id;

    
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_user_id", nullable = false, updatable = false)
    private User employee;

    
    @Column(name = "employee_id", nullable = false, updatable = false, length = 64)
    private String employeeId;

    @Column(length = 80)
    private String gender;

    @Column(length = 80)
    private String ethnicity;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private DisclosureStatus disability;

    @Column(name = "veteran_status", length = 80)
    private String veteranStatus;

    @Column(name = "age_group", length = 40)
    private String ageGroup;

    @Enumerated(EnumType.STRING)
    @Column(name = "sexual_orientation", length = 20)
    private DisclosureStatus sexualOrientation;

    @Column(name = "data_collected_date")
    private LocalDate dataCollectedDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "consent_status", nullable = false, length = 20)
    private ConsentStatus consentStatus;
}
