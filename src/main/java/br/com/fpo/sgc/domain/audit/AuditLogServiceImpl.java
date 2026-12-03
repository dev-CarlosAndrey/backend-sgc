package br.com.fpo.sgc.domain.audit;

import br.com.fpo.sgc.common.security.ChannelActor;
import br.com.fpo.sgc.common.util.SearchTerm;
import br.com.fpo.sgc.domain.audit.dto.AuditLogResponseDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuditLogServiceImpl implements AuditLogService {

    private final AuditLogRepository auditLogRepository;

    @Override
    @Transactional
    public void log(String entityName, Long entityId, String action, String performedBy, String details) {
        AuditLog auditLog = AuditLog.builder()
                .entityName(entityName)
                .entityId(entityId)
                .action(action)
                .performedBy(currentUser())
                .details(details)
                .build();

        auditLogRepository.save(auditLog);
    }

    // Responsável = usuário autenticado; no WhatsApp, o remetente identificado; "SYSTEM" nos demais casos
    // (ChannelActor). O parâmetro performedBy de log(...) é ignorado (os services passavam o nome do registro).
    private String currentUser() {
        return ChannelActor.resolve();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AuditLogResponseDTO> findByEntity(String entityName, Long entityId, Pageable pageable) {
        return auditLogRepository.findByEntityNameAndEntityId(entityName, entityId, pageable)
                .map(AuditLogResponseDTO::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AuditLogResponseDTO> findAll(String q, Pageable pageable) {
        return auditLogRepository.search(SearchTerm.toLikePattern(q), pageable).map(AuditLogResponseDTO::fromEntity);
    }
}