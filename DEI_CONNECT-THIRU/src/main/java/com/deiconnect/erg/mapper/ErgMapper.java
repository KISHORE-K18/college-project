package com.deiconnect.erg.mapper;

import com.deiconnect.erg.dto.ErgResponse;
import com.deiconnect.erg.entity.ERG;
import org.springframework.stereotype.Component;

@Component
public class ErgMapper {

    public ErgResponse toResponse(ERG erg) {
        return new ErgResponse(
                erg.getId(),
                erg.getErgName(),
                erg.getFocus(),
                erg.getMission(),
                erg.getExecutiveSponsor() == null ? null : erg.getExecutiveSponsor().getId(),
                erg.getErgLead() == null ? null : erg.getErgLead().getId(),
                erg.getMemberCount(),
                erg.getFoundedDate(),
                erg.getStatus(),
                erg.getCreatedDate(),
                erg.getLastModifiedDate());
    }
}
