package br.com.fpo.sgc.domain.user.dto;

import br.com.fpo.sgc.domain.user.Role;

/**
 * Usuário embutido em outras respostas (ex.: técnico da OS) sem e-mail nem telefone: os dados de contato só
 * saem em /users, restrito ao ADMIN (LGPD).
 */
public record UserSummaryDTO(
        Long id,
        String name,
        Role role
) {
}
