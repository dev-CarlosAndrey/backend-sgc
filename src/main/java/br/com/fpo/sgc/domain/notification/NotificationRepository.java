package br.com.fpo.sgc.domain.notification;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    // Tentativa do WhatsApp aceita pela Meta com este wamid, já com OS e destinatário carregados: quem
    // chama (NotificationServiceImpl) não é transacional, e o fallback lê os dados do destinatário.
    @Query("SELECT n FROM Notification n JOIN FETCH n.serviceOrder JOIN FETCH n.recipient " +
            "WHERE n.providerMessageId = :providerMessageId AND n.channel = :channel")
    List<Notification> findByProviderMessageIdFetchingOrderAndRecipient(
            @Param("providerMessageId") String providerMessageId,
            @Param("channel") NotificationChannel channel);

    // Transição atômica SENT -> FAILED: com eventos "failed" simultâneos da Meta, só uma chamada recebe 1 (e
    // aciona o fallback); as demais recebem 0. @Transactional aqui porque quem chama não é transacional.
    @Transactional
    @Modifying
    @Query("UPDATE Notification n SET n.deliveryStatus = br.com.fpo.sgc.domain.notification.NotificationStatus.FAILED, " +
            "n.errorMessage = :errorMessage, n.updatedAt = :now " +
            "WHERE n.id = :id AND n.deliveryStatus = br.com.fpo.sgc.domain.notification.NotificationStatus.SENT")
    int markSentAsFailed(@Param("id") Long id, @Param("errorMessage") String errorMessage, @Param("now") Instant now);

    Page<Notification> findByServiceOrderIdAndActiveTrue(Long serviceOrderId, Pageable pageable);

    // Base do relatório de notificações: tentativas no período, ordenadas para que as tentativas de uma
    // mesma notificação (OS + destinatário, em sequência) fiquem contíguas.
    @Query("SELECT n FROM Notification n WHERE n.active = true " +
            "AND (:from IS NULL OR n.createdAt >= :from) AND (:to IS NULL OR n.createdAt < :to) " +
            "AND (:companyId IS NULL OR n.serviceOrder.sector.building.company.id = :companyId) " +
            "ORDER BY n.serviceOrder.id, n.recipient.id, n.createdAt, n.id")
    List<Notification> findForReport(@Param("from") Instant from, @Param("to") Instant to,
                                     @Param("companyId") Long companyId);
}
