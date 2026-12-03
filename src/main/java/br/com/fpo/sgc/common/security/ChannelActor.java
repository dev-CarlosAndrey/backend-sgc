package br.com.fpo.sgc.common.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.function.Supplier;

/**
 * Responsável pelas ações registradas em auditoria e no histórico de status (RN11).
 *
 * No painel, é o usuário autenticado. Em canais sem login (o webhook do WhatsApp), o fluxo informa quem
 * mandou a mensagem com {@link #callAs}, e a auditoria passa a registrar esse remetente em vez de "SYSTEM".
 * Sem usuário logado e sem remetente informado, continua "SYSTEM".
 */
public final class ChannelActor {

    public static final String SYSTEM = "SYSTEM";
    private static final int MAX_LENGTH = 150; // tamanho de performed_by e changed_by
    private static final ThreadLocal<String> CURRENT = new ThreadLocal<>();

    private ChannelActor() {
    }

    /** Executa a ação tendo {@code actor} como responsável, quando não houver usuário autenticado. */
    public static <T> T callAs(String actor, Supplier<T> action) {
        String previous = CURRENT.get();
        CURRENT.set(actor);
        try {
            return action.get();
        } finally {
            if (previous == null) {
                CURRENT.remove();
            } else {
                CURRENT.set(previous);
            }
        }
    }

    /** Identificação do remetente do WhatsApp: "WhatsApp: Maria (5588999999999)". */
    public static String whatsApp(String phone, String displayName) {
        String name = displayName == null || displayName.isBlank() ? "" : displayName.strip() + " ";
        String actor = "WhatsApp: " + name + "(" + phone + ")";
        return actor.length() > MAX_LENGTH ? actor.substring(0, MAX_LENGTH) : actor;
    }

    public static String resolve() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getName())) {
            return auth.getName();
        }
        String channelActor = CURRENT.get();
        return channelActor != null ? channelActor : SYSTEM;
    }
}
