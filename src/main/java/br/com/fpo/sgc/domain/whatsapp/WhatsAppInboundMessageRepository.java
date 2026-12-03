package br.com.fpo.sgc.domain.whatsapp;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public interface WhatsAppInboundMessageRepository extends JpaRepository<WhatsAppInboundMessage, Long> {
    boolean existsByMessageId(String messageId);

    @Transactional
    void deleteByMessageId(String messageId);
}
