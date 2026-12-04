package br.com.fpo.sgc.domain.user;

import br.com.fpo.sgc.common.exception.BusinessException;
import br.com.fpo.sgc.domain.audit.AuditLogService;
import br.com.fpo.sgc.domain.user.dto.UserRequestDTO;
import br.com.fpo.sgc.domain.user.mapper.UserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

// O nome do usuário é o login (RF01). Dois usuários ativos com o mesmo nome fariam o login
// (findByNameAndActiveTrue) falhar para os dois, então o cadastro e a edição recusam nome repetido
// entre os ativos. Um usuário inativo não bloqueia o nome.
class UserServiceImplNameUniquenessTest {

    private UserRepository userRepository;
    private UserMapper userMapper;
    private UserServiceImpl service;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        userMapper = mock(UserMapper.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        when(passwordEncoder.encode(any())).thenReturn("hash");
        service = new UserServiceImpl(userRepository, passwordEncoder, mock(AuditLogService.class), userMapper);
        when(userRepository.save(any())).thenAnswer(i -> {
            User u = i.getArgument(0);
            if (u.getId() == null) u.setId(10L);
            return u;
        });
    }

    private static UserRequestDTO dto(String name, String email) {
        return new UserRequestDTO(name, email, "segredo123", null, Role.USER);
    }

    @Test
    void criar_comNomeDeOutroUsuarioAtivo_recusa() {
        when(userRepository.existsByEmail("nova@fpo.edu.br")).thenReturn(false);
        when(userRepository.existsByNameAndActiveTrue("Maria Silva")).thenReturn(true);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.create(dto("Maria Silva", "nova@fpo.edu.br")));

        assertTrue(ex.getMessage().contains("nome"));
        verify(userRepository, never()).save(any());
    }

    @Test
    void criar_comNomeLivreEntreOsAtivos_salva() {
        when(userRepository.existsByEmail("nova@fpo.edu.br")).thenReturn(false);
        when(userRepository.existsByNameAndActiveTrue("Maria Silva")).thenReturn(false);
        when(userMapper.toEntity(any(), any())).thenReturn(User.builder().name("Maria Silva").email("nova@fpo.edu.br").role(Role.USER).active(true).build());

        service.create(dto("Maria Silva", "nova@fpo.edu.br"));

        verify(userRepository).save(any());
    }

    @Test
    void editar_paraNomeDeOutroUsuarioAtivo_recusa() {
        User atual = User.builder().id(7L).name("Maria").email("maria@fpo.edu.br").role(Role.USER).active(true).build();
        when(userRepository.findById(7L)).thenReturn(Optional.of(atual));
        when(userRepository.existsByNameAndActiveTrueAndIdNot("Maria Silva", 7L)).thenReturn(true);

        assertThrows(BusinessException.class, () -> service.update(7L, dto("Maria Silva", "maria@fpo.edu.br")));

        verify(userRepository, never()).save(any());
        assertEquals("Maria", atual.getName());
    }

    @Test
    void editar_mantendoOProprioNome_salva() {
        User atual = User.builder().id(7L).name("Maria").email("maria@fpo.edu.br").role(Role.USER).active(true).build();
        when(userRepository.findById(7L)).thenReturn(Optional.of(atual));
        when(userRepository.existsByNameAndActiveTrueAndIdNot("Maria", 7L)).thenReturn(false);

        service.update(7L, dto("Maria", "maria@fpo.edu.br"));

        verify(userRepository).save(atual);
    }
}
