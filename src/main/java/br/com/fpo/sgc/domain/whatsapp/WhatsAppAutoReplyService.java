package br.com.fpo.sgc.domain.whatsapp;

import br.com.fpo.sgc.common.security.ChannelActor;
import br.com.fpo.sgc.domain.notification.WhatsAppNotificationSender;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * Reage a toda mensagem de texto recebida no número comercial do WhatsApp (RF14/RF15/RF16): se o texto
 * estiver no formato de abertura de OS ({@link WhatsAppServiceOrderCommand}), delega a criação do chamado
 * para {@link WhatsAppServiceOrderIntakeService}; se for um comando de consulta de status
 * ({@link WhatsAppServiceOrderStatusQueryCommand}), delega para
 * {@link WhatsAppServiceOrderStatusQueryService}; se for uma avaliação ({@link WhatsAppServiceOrderRatingCommand}),
 * para {@link WhatsAppServiceOrderRatingService}; caso contrário, responde com a mensagem de boas-vindas.
 * Roda fora da requisição do webhook ({@code @Async}, ver {@code AsyncConfig}) para não atrasar a resposta
 * que a Meta espera; falha de envio ou de processamento nunca deve propagar para o webhook.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WhatsAppAutoReplyService {

    private static final int MAX_OPEN_ATTEMPTS = 3;

    private final WhatsAppNotificationSender whatsAppNotificationSender;
    private final WhatsAppServiceOrderIntakeService intakeService;
    private final WhatsAppServiceOrderStatusQueryService statusQueryService;
    private final WhatsAppServiceOrderRatingService ratingService;
    private final WhatsAppInboundMessageRegistry inboundMessageRegistry;

    @Async
    public void handleIncomingMessage(String messageId, String fromPhoneNumber, String displayName, String text) {
        if (!whatsAppNotificationSender.isConfigured()) {
            return;
        }
        String reply;
        try {
            // Auditoria e histórico registram o remetente, não "SYSTEM" (RN11).
            reply = ChannelActor.callAs(ChannelActor.whatsApp(fromPhoneNumber, displayName),
                    () -> process(fromPhoneNumber, displayName, text));
        } catch (Exception e) {
            log.error("Falha ao processar mensagem {} do WhatsApp de {}", messageId, fromPhoneNumber, e);
            releaseForRedelivery(messageId);
            reply = WhatsAppMessageTemplates.processingFailedMessage();
        }

        // Separado do processamento: se só a resposta falhar, a OS já foi aberta e a mensagem não pode ser
        // liberada para novo processamento (abriria uma OS duplicada).
        try {
            whatsAppNotificationSender.sendText(fromPhoneNumber, reply);
        } catch (Exception e) {
            log.warn("Falha ao responder mensagem do WhatsApp de {}: {}", fromPhoneNumber, e.getMessage());
        }
    }

    private String process(String fromPhoneNumber, String displayName, String text) {
        return WhatsAppServiceOrderCommand.parse(text)
                .<String>map(command -> replyFor(openWithRetry(command, fromPhoneNumber, displayName)))
                .or(() -> WhatsAppServiceOrderStatusQueryCommand.parse(text)
                        .map(command -> replyFor(statusQueryService.query(command, fromPhoneNumber))))
                .or(() -> WhatsAppServiceOrderRatingCommand.parse(text)
                        .map(command -> replyFor(ratingService.rate(command, fromPhoneNumber))))
                .orElseGet(WhatsAppMessageTemplates::welcomeMessage);
    }

    // Mensagens simultâneas de um telefone novo disputam a criação do mesmo usuário (chave única do e-mail):
    // só uma vence. A transação perdedora foi desfeita por inteiro, então basta repetir em uma nova, que já
    // enxerga o usuário criado. O mesmo vale para deadlock/lock timeout.
    private WhatsAppServiceOrderIntakeService.IntakeResult openWithRetry(
            WhatsAppServiceOrderCommand command, String fromPhoneNumber, String displayName) {
        for (int attempt = 1; ; attempt++) {
            try {
                return intakeService.open(command, fromPhoneNumber, displayName);
            } catch (DataIntegrityViolationException | ConcurrencyFailureException e) {
                if (attempt >= MAX_OPEN_ATTEMPTS) {
                    throw e;
                }
                log.warn("Conflito ao abrir OS pelo WhatsApp para {} (tentativa {}/{}): repetindo",
                        fromPhoneNumber, attempt, MAX_OPEN_ATTEMPTS);
            }
        }
    }

    private void releaseForRedelivery(String messageId) {
        try {
            inboundMessageRegistry.release(messageId);
        } catch (Exception e) {
            log.warn("Não foi possível liberar a mensagem {} do WhatsApp: {}", messageId, e.getMessage());
        }
    }

    private String replyFor(WhatsAppServiceOrderIntakeService.IntakeResult result) {
        return switch (result) {
            case WhatsAppServiceOrderIntakeService.IntakeResult.Success success ->
                    WhatsAppMessageTemplates.serviceOrderCreatedMessage(
                            success.serviceOrder().id(),
                            success.serviceOrder().sector().name(),
                            success.serviceOrder().asset() != null);
            case WhatsAppServiceOrderIntakeService.IntakeResult.SectorNotFound sectorNotFound ->
                    WhatsAppMessageTemplates.sectorNotFoundMessage(sectorNotFound.sectorName());
            case WhatsAppServiceOrderIntakeService.IntakeResult.AssetNotFound assetNotFound ->
                    WhatsAppMessageTemplates.assetNotFoundMessage(assetNotFound.tagNumber());
            case WhatsAppServiceOrderIntakeService.IntakeResult.NotAuthorized ignored ->
                    WhatsAppMessageTemplates.notAuthorizedMessage();
            case WhatsAppServiceOrderIntakeService.IntakeResult.RateLimited rateLimited ->
                    WhatsAppMessageTemplates.rateLimitedMessage(rateLimited.maxPerHour());
        };
    }

    private String replyFor(WhatsAppServiceOrderStatusQueryService.StatusQueryResult result) {
        return switch (result) {
            case WhatsAppServiceOrderStatusQueryService.StatusQueryResult.NoHistory ignored ->
                    WhatsAppMessageTemplates.noServiceOrderHistoryMessage();
            case WhatsAppServiceOrderStatusQueryService.StatusQueryResult.NotFound notFound ->
                    WhatsAppMessageTemplates.serviceOrderNotFoundForPhoneMessage(notFound.serviceOrderId());
            case WhatsAppServiceOrderStatusQueryService.StatusQueryResult.Single single ->
                    WhatsAppMessageTemplates.serviceOrderStatusMessage(single.serviceOrder());
            case WhatsAppServiceOrderStatusQueryService.StatusQueryResult.RecentList recentList ->
                    WhatsAppMessageTemplates.serviceOrderListMessage(recentList.serviceOrders());
        };
    }

    private String replyFor(WhatsAppServiceOrderRatingService.RatingResult result) {
        return switch (result) {
            case WhatsAppServiceOrderRatingService.RatingResult.InvalidFormat ignored ->
                    WhatsAppMessageTemplates.ratingFormatMessage();
            case WhatsAppServiceOrderRatingService.RatingResult.NotFound notFound ->
                    WhatsAppMessageTemplates.serviceOrderNotFoundForPhoneMessage(notFound.serviceOrderId());
            case WhatsAppServiceOrderRatingService.RatingResult.Rejected rejected ->
                    WhatsAppMessageTemplates.ratingRejectedMessage(rejected.reason());
            case WhatsAppServiceOrderRatingService.RatingResult.Success success ->
                    WhatsAppMessageTemplates.ratingRegisteredMessage(success.serviceOrderId(), success.score());
        };
    }
}
