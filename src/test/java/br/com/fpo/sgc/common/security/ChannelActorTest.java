package br.com.fpo.sgc.common.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// RN11: ações do WhatsApp são registradas com o remetente; o usuário logado continua prevalecendo.
class ChannelActorTest {

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void semUsuarioNemRemetente_eSystem() {
        assertEquals("SYSTEM", ChannelActor.resolve());
    }

    @Test
    void dentroDoFluxoDoWhatsApp_registraORemetente_eRestauraDepois() {
        String dentro = ChannelActor.callAs(ChannelActor.whatsApp("5588999999999", "Maria"), ChannelActor::resolve);

        assertEquals("WhatsApp: Maria (5588999999999)", dentro);
        assertEquals("SYSTEM", ChannelActor.resolve());
    }

    @Test
    void usuarioAutenticadoPrevalece() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "admin", null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));

        assertEquals("admin", ChannelActor.callAs("WhatsApp: x (1)", ChannelActor::resolve));
    }

    @Test
    void nomeLongo_eTruncadoNoTamanhoDaColuna() {
        assertTrue(ChannelActor.whatsApp("5588999999999", "M".repeat(300)).length() <= 150);
        assertEquals("WhatsApp: (5588999999999)", ChannelActor.whatsApp("5588999999999", " "));
    }
}
