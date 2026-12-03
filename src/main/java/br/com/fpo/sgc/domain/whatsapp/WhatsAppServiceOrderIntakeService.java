package br.com.fpo.sgc.domain.whatsapp;

import br.com.fpo.sgc.domain.serviceorder.ServiceOrderRepository;
import br.com.fpo.sgc.domain.user.UserRepository;
import org.springframework.beans.factory.annotation.Value;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import br.com.fpo.sgc.domain.asset.Asset;
import br.com.fpo.sgc.domain.asset.AssetRepository;
import br.com.fpo.sgc.domain.location.sector.Sector;
import br.com.fpo.sgc.domain.location.sector.SectorRepository;
import br.com.fpo.sgc.domain.serviceorder.ServiceOrderChannel;
import br.com.fpo.sgc.domain.serviceorder.ServiceOrderPriority;
import br.com.fpo.sgc.domain.serviceorder.ServiceOrderService;
import br.com.fpo.sgc.domain.serviceorder.dto.ServiceOrderRequestDTO;
import br.com.fpo.sgc.domain.serviceorder.dto.ServiceOrderResponseDTO;
import br.com.fpo.sgc.domain.user.User;
import br.com.fpo.sgc.domain.user.UserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Abre uma OS a partir de um {@link WhatsAppServiceOrderCommand} já interpretado (RF15). Ordem das
 * verificações: formato (já validado no parse), número autorizado, limite de frequência, setor, bem e, só
 * então, o cadastro do número (RN10). Decisões de produto: por padrão qualquer número pode abrir chamado (um
 * {@link User} é criado na hora, via {@link UserService#findOrCreateByPhone}); com
 * {@code whatsapp.intake.registered-only=true}, só telefones já cadastrados e ativos abrem chamado (7.5 a).
 * Cada número abre no máximo {@code whatsapp.intake.max-orders-per-hour} chamados por hora (0 desliga o
 * limite). Setor e bem são casados por nome/tombamento exatos
 * (sem busca aproximada, para manter o fluxo em uma única mensagem); prioridade não é perguntada — toda OS
 * aberta pelo WhatsApp entra como MEDIUM.
 */
@Service
class WhatsAppServiceOrderIntakeService {

    private final SectorRepository sectorRepository;
    private final AssetRepository assetRepository;
    private final UserService userService;
    private final ServiceOrderService serviceOrderService;
    private final UserRepository userRepository;
    private final ServiceOrderRepository serviceOrderRepository;
    private final boolean registeredOnly;
    private final int maxOrdersPerHour;

    WhatsAppServiceOrderIntakeService(SectorRepository sectorRepository,
                                      AssetRepository assetRepository,
                                      UserService userService,
                                      ServiceOrderService serviceOrderService,
                                      UserRepository userRepository,
                                      ServiceOrderRepository serviceOrderRepository,
                                      @Value("${whatsapp.intake.registered-only:false}") boolean registeredOnly,
                                      @Value("${whatsapp.intake.max-orders-per-hour:5}") int maxOrdersPerHour) {
        this.sectorRepository = sectorRepository;
        this.assetRepository = assetRepository;
        this.userService = userService;
        this.serviceOrderService = serviceOrderService;
        this.userRepository = userRepository;
        this.serviceOrderRepository = serviceOrderRepository;
        this.registeredOnly = registeredOnly;
        this.maxOrdersPerHour = maxOrdersPerHour;
    }

    // Limite por hora sem condição de corrida: a linha do usuário é travada (FOR UPDATE) antes da contagem,
    // então mensagens simultâneas do mesmo número entram em fila e cada uma conta as OS já gravadas pelas
    // anteriores. READ_COMMITTED faz a contagem enxergar esses commits (no REPEATABLE READ padrão do MySQL ela
    // leria uma foto antiga). Telefone novo: a chave única do e-mail sintético serializa a criação do usuário;
    // as mensagens perdedoras falham e são repetidas pelo WhatsAppAutoReplyService, já caindo na trava.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    IntakeResult open(WhatsAppServiceOrderCommand command, String fromPhone, String displayName) {
        Optional<User> known = userRepository.findByPhoneForUpdate(fromPhone);
        if (registeredOnly && known.filter(user -> Boolean.TRUE.equals(user.getActive())).isEmpty()) {
            return IntakeResult.notAuthorized();
        }
        if (known.isPresent() && maxOrdersPerHour > 0) {
            long recent = serviceOrderRepository.countByRequesterIdAndChannelAndCreatedAtGreaterThanEqual(
                    known.get().getId(), ServiceOrderChannel.WHATSAPP, Instant.now().minus(Duration.ofHours(1)));
            if (recent >= maxOrdersPerHour) {
                return IntakeResult.rateLimited(maxOrdersPerHour);
            }
        }

        Sector sector = sectorRepository.findByNameIgnoreCaseAndActiveTrue(command.sectorName()).orElse(null);
        if (sector == null) {
            return IntakeResult.sectorNotFound(command.sectorName());
        }

        Asset asset = null;
        if (command.assetTagNumber() != null) {
            asset = assetRepository.findByTagNumberIgnoreCaseAndActiveTrue(command.assetTagNumber()).orElse(null);
            if (asset == null) {
                return IntakeResult.assetNotFound(command.assetTagNumber());
            }
        }

        User requester = known.orElseGet(() -> userService.findOrCreateByPhone(fromPhone, displayName));

        ServiceOrderRequestDTO dto = new ServiceOrderRequestDTO(
                buildTitle(command.problemDescription()),
                command.problemDescription(),
                ServiceOrderPriority.MEDIUM,
                requester.getId(),
                asset != null ? asset.getId() : null,
                sector.getId());

        ServiceOrderResponseDTO created = serviceOrderService.create(dto, ServiceOrderChannel.WHATSAPP);
        return IntakeResult.success(created);
    }

    // Título obrigatório (5-150 caracteres) que o formato do WhatsApp não pede separadamente.
    private String buildTitle(String problemDescription) {
        String firstLine = problemDescription.lines().findFirst().orElse(problemDescription).trim();
        String title = "Chamado via WhatsApp: " + firstLine;
        return title.length() > 150 ? title.substring(0, 150) : title;
    }

    sealed interface IntakeResult {
        record Success(ServiceOrderResponseDTO serviceOrder) implements IntakeResult {}
        record SectorNotFound(String sectorName) implements IntakeResult {}
        record AssetNotFound(String tagNumber) implements IntakeResult {}
        record NotAuthorized() implements IntakeResult {}
        record RateLimited(int maxPerHour) implements IntakeResult {}

        static IntakeResult success(ServiceOrderResponseDTO so) {
            return new Success(so);
        }

        static IntakeResult sectorNotFound(String sectorName) {
            return new SectorNotFound(sectorName);
        }

        static IntakeResult assetNotFound(String tagNumber) {
            return new AssetNotFound(tagNumber);
        }

        static IntakeResult notAuthorized() {
            return new NotAuthorized();
        }

        static IntakeResult rateLimited(int maxPerHour) {
            return new RateLimited(maxPerHour);
        }
    }
}
