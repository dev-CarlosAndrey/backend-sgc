package br.com.fpo.sgc.common.security;

import br.com.fpo.sgc.domain.audit.AuditLogController;
import br.com.fpo.sgc.domain.audit.AuditLogService;
import br.com.fpo.sgc.domain.employee.EmployeeController;
import br.com.fpo.sgc.domain.employee.EmployeeService;
import br.com.fpo.sgc.domain.user.UserController;
import br.com.fpo.sgc.domain.user.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authorization.method.AuthorizationManagerBeforeMethodInterceptor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

/**
 * Leituras com dados pessoais ou de auditoria são exclusivas do ADMIN (RF34 e LGPD): técnico e solicitante
 * recebem 403. Cada controller é envolvido pelo mesmo interceptador que aplica o @PreAuthorize em produção,
 * sem subir o contexto da aplicação.
 */
class RestrictedReadAccessTest {

    private final Pageable page = PageRequest.of(0, 10);

    private final AuditLogController audit = secured(new AuditLogController(mock(AuditLogService.class)));
    private final UserController users = secured(new UserController(mock(UserService.class)));
    private final EmployeeController employees = secured(new EmployeeController(mock(EmployeeService.class)));

    @SuppressWarnings("unchecked")
    private static <T> T secured(T controller) {
        ProxyFactory factory = new ProxyFactory(controller);
        factory.setProxyTargetClass(true);
        factory.addAdvisor(AuthorizationManagerBeforeMethodInterceptor.preAuthorize());
        return (T) factory.getProxy();
    }

    private static void loginAs(String role) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                role.toLowerCase(), null, List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest
    @ValueSource(strings = {"TECHNICIAN", "USER"})
    void naoAdministrador_recebe403NaAuditoria(String role) {
        loginAs(role);

        assertThrows(AccessDeniedException.class, () -> audit.findAll(null, page));
        assertThrows(AccessDeniedException.class, () -> audit.findByEntity("ServiceOrder", 1L, page));
    }

    @ParameterizedTest
    @ValueSource(strings = {"TECHNICIAN", "USER"})
    void naoAdministrador_recebe403NosCadastrosComDadosPessoais(String role) {
        loginAs(role);

        assertThrows(AccessDeniedException.class, () -> users.findAll(null, null, page));
        assertThrows(AccessDeniedException.class, () -> users.findById(1L));
        assertThrows(AccessDeniedException.class, () -> employees.findAll(null, null, null, page));
        assertThrows(AccessDeniedException.class, () -> employees.findById(1L));
    }

    @Test
    void administrador_temAcesso() {
        loginAs("ADMIN");

        assertDoesNotThrow(() -> audit.findAll(null, page));
        assertDoesNotThrow(() -> users.findAll(null, null, page));
        assertDoesNotThrow(() -> employees.findAll(null, null, null, page));
    }
}
