package br.com.fpo.sgc.domain.serviceorder.dto;

import br.com.fpo.sgc.domain.asset.dto.AssetResponseDTO;
import br.com.fpo.sgc.domain.location.sector.dto.SectorResponseDTO;
import br.com.fpo.sgc.domain.serviceorder.ServiceOrderChannel;
import br.com.fpo.sgc.domain.serviceorder.ServiceOrderPriority;
import br.com.fpo.sgc.domain.serviceorder.ServiceOrderStatus;
import br.com.fpo.sgc.domain.user.dto.UserResponseDTO;
import br.com.fpo.sgc.domain.user.dto.UserSummaryDTO;

import java.math.BigDecimal;
import java.time.Instant;

public record ServiceOrderResponseDTO(
        Long id,
        String title,
        String description,
        ServiceOrderStatus status,
        ServiceOrderPriority priority,
        ServiceOrderChannel channel,
        UserResponseDTO requester,
        UserSummaryDTO technician,
        AssetResponseDTO asset,
        SectorResponseDTO sector,
        String solutionDetails,
        Instant closedAt,
        BigDecimal cost,
        Boolean active,
        Instant createdAt,
        Integer rating
) {
}
