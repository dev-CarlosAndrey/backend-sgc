package br.com.fpo.sgc.domain.employee.dto;

/**
 * Funcionário embutido em outras respostas (ex.: responsável pelo bem), que qualquer autenticado pode ler.
 * Sem CPF, e-mail, telefone ou matrícula: o cadastro completo só sai em /employees, restrito ao ADMIN (LGPD).
 */
public record EmployeeSummaryDTO(
        Long id,
        String name,
        String position,
        Long sectorId,
        String sectorName
) {
}
