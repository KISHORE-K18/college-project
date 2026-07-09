package com.deiconnect.erg.service;

import com.deiconnect.common.audit.AuditLogWriter;
import com.deiconnect.common.enums.Role;
import com.deiconnect.common.exception.ForbiddenOperationException;
import com.deiconnect.common.exception.ResourceNotFoundException;
import com.deiconnect.erg.dto.CreateErgRequest;
import com.deiconnect.erg.dto.ErgResponse;
import com.deiconnect.erg.dto.UpdateErgRequest;
import com.deiconnect.erg.entity.ERG;
import com.deiconnect.erg.enums.ErgFocus;
import com.deiconnect.erg.enums.ErgStatus;
import com.deiconnect.erg.enums.MembershipStatus;
import com.deiconnect.erg.mapper.ErgMapper;
import com.deiconnect.erg.repository.ErgMembershipRepository;
import com.deiconnect.erg.repository.ErgRepository;
import com.deiconnect.iam.repository.UserRepository;
import com.deiconnect.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;


@Service
@RequiredArgsConstructor
public class ErgService {

    private final ErgRepository ergRepository;
    private final ErgMembershipRepository membershipRepository;
    private final UserRepository userRepository;
    private final ErgMapper ergMapper;
    private final AuditLogWriter auditLogWriter;

    @Transactional
    public ErgResponse create(CreateErgRequest request) {
        requireUserExists(request.ergLeadId());
        ERG erg = ERG.builder()
                .ergName(request.ergName())
                .focus(request.focus())
                .mission(request.mission())
                .ergLead(userRepository.getReferenceById(request.ergLeadId()))
                .executiveSponsor(resolveSponsor(request.executiveSponsorId()))
                .memberCount(0)
                .foundedDate(request.foundedDate())
                .status(ErgStatus.ACTIVE)
                .build();
        erg = ergRepository.save(erg);
        auditLogWriter.record("CREATE_ERG", "ERG", erg.getId());
        return ergMapper.toResponse(erg);
    }

    @Transactional
    public ErgResponse update(Long id, UpdateErgRequest request) {
        ERG erg = findOrThrow(id);
        boolean leadScoped = SecurityUtils.getCurrentRole() == Role.ERG_LEAD;
        if (leadScoped) {
            ensureOwnChapter(erg);
        }

        erg.setErgName(request.ergName());
        erg.setFocus(request.focus());
        erg.setMission(request.mission());
        erg.setFoundedDate(request.foundedDate());
        erg.setStatus(request.status());

       
        if (!leadScoped) {
            requireUserExists(request.ergLeadId());
            erg.setErgLead(userRepository.getReferenceById(request.ergLeadId()));
            erg.setExecutiveSponsor(resolveSponsor(request.executiveSponsorId()));
        }

        erg = ergRepository.save(erg);
        auditLogWriter.record("UPDATE_ERG", "ERG", erg.getId());
        return ergMapper.toResponse(erg);
    }

    @Transactional(readOnly = true)
    public Page<ErgResponse> search(ErgFocus focus, ErgStatus status, Pageable pageable) {
        return ergRepository.search(focus, status, pageable).map(ergMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public ErgResponse getById(Long id) {
        return ergMapper.toResponse(findOrThrow(id));
    }

    

    public ERG findOrThrow(Long id) {
        return ergRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("ERG", id));
    }

   
    public ERG requireManageableChapter(Long ergId) {
        ERG erg = findOrThrow(ergId);
        Role role = SecurityUtils.getCurrentRole();
        if (role == Role.DEI_MANAGER || role == Role.ADMIN) {
            return erg;
        }
        if (role == Role.ERG_LEAD) {
            ensureOwnChapter(erg);
            return erg;
        }
        throw new ForbiddenOperationException("You are not permitted to manage this chapter");
    }


    @Transactional
    public void recomputeMemberCount(Long ergId) {
        ERG erg = findOrThrow(ergId);
        int active = membershipRepository.countByErg_IdAndStatus(ergId, MembershipStatus.ACTIVE);
        erg.setMemberCount(active);
        ergRepository.save(erg);
    }

    private void ensureOwnChapter(ERG erg) {
        Long leadId = erg.getErgLead() == null ? null : erg.getErgLead().getId();
        if (!Objects.equals(leadId, SecurityUtils.getCurrentUserId())) {
            throw new ForbiddenOperationException("You may only manage your own ERG chapter");
        }
    }

    private com.deiconnect.iam.entity.User resolveSponsor(Long sponsorId) {
        if (sponsorId == null) {
            return null;
        }
        requireUserExists(sponsorId);
        return userRepository.getReferenceById(sponsorId);
    }

    private void requireUserExists(Long userId) {
        if (!userRepository.existsById(userId)) {
            throw new ResourceNotFoundException("User", userId);
        }
    }
}
