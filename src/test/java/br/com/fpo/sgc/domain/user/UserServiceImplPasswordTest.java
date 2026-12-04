package br.com.fpo.sgc.domain.user;

import br.com.fpo.sgc.common.exception.BusinessException;
import br.com.fpo.sgc.domain.audit.AuditLogService;
import br.com.fpo.sgc.domain.user.dto.UserRequestDTO;
import br.com.fpo.sgc.domain.user.mapper.UserMapper;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

// A senha é obrigatória no cadastro, mas opcional na edição: o painel envia a senha vazia quando o
// administrador só muda nome, e-mail, telefone ou perfil, e a senha atual deve ser mantida.
class UserServiceImplPasswordTest {

    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private UserServiceImpl service;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        when(passwordEncoder.encode(any())).thenReturn("novo-hash");
        when(userRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        service = new UserServiceImpl(userRepository, passwordEncoder, mock(AuditLogService.class), mock(UserMapper.class));
    }

    @Test
    void dtoSemSenha_passaNaValidacao() {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        UserRequestDTO dto = new UserRequestDTO("Maria", "maria@fpo.edu.br", null, null, Role.USER);

        assertTrue(validator.validateProperty(dto, "password").isEmpty());
    }

    @Test
    void editar_semSenha_mantemASenhaAtual() {
        User atual = User.builder().id(7L).name("Maria").email("maria@fpo.edu.br").password("hash-antigo")
                .role(Role.USER).active(true).build();
        when(userRepository.findById(7L)).thenReturn(Optional.of(atual));

        service.update(7L, new UserRequestDTO("Maria", "maria@fpo.edu.br", null, "5588999990000", Role.TECHNICIAN));

        assertEquals("hash-antigo", atual.getPassword());
        assertEquals(Role.TECHNICIAN, atual.getRole());
        verify(passwordEncoder, never()).encode(any());
        verify(userRepository).save(atual);
    }

    @Test
    void editar_comSenhaNova_trocaASenha() {
        User atual = User.builder().id(7L).name("Maria").email("maria@fpo.edu.br").password("hash-antigo")
                .role(Role.USER).active(true).build();
        when(userRepository.findById(7L)).thenReturn(Optional.of(atual));

        service.update(7L, new UserRequestDTO("Maria", "maria@fpo.edu.br", "senha-nova", null, Role.USER));

        assertEquals("novo-hash", atual.getPassword());
    }

    @Test
    void criar_semSenha_recusa() {
        assertThrows(BusinessException.class,
                () -> service.create(new UserRequestDTO("Maria", "maria@fpo.edu.br", null, null, Role.USER)));
        verify(userRepository, never()).save(any());
    }
}
