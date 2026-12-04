package br.com.fpo.sgc.domain.user.dto;

import br.com.fpo.sgc.domain.user.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UserRequestDTO(
        @NotBlank(message = "O nome é obrigatório")
        @Size(min = 3, max = 100, message = "O nome deve ter entre 3 e 100 caracteres")
        String name,

        @NotBlank(message = "O e-mail é obrigatório")
        @Email(message = "E-mail em formato inválido")
        String email,

        // Obrigatória só no cadastro (conferido em UserServiceImpl.create). Na edição, nula mantém a
        // senha atual, como o painel envia quando o campo fica em branco.
        @Size(min = 6, message = "A senha deve ter no mínimo 6 caracteres")
        String password,

        String phone,

        @NotNull(message = "O perfil (role) é obrigatório")
        Role role
) {}