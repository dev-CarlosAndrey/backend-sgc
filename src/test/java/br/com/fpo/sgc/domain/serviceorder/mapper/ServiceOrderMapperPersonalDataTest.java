package br.com.fpo.sgc.domain.serviceorder.mapper;

import br.com.fpo.sgc.domain.asset.Asset;
import br.com.fpo.sgc.domain.asset.mapper.AssetMapper;
import br.com.fpo.sgc.domain.employee.Employee;
import br.com.fpo.sgc.domain.employee.mapper.EmployeeMapper;
import br.com.fpo.sgc.domain.location.sector.mapper.SectorMapper;
import br.com.fpo.sgc.domain.serviceorder.ServiceOrder;
import br.com.fpo.sgc.domain.user.Role;
import br.com.fpo.sgc.domain.user.User;
import br.com.fpo.sgc.domain.user.mapper.UserMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

// LGPD: /users e /employees são só do ADMIN; OS e bens, que os demais perfis leem, não podem expor o CPF e o
// contato do responsável pelo bem nem o contato do técnico.
class ServiceOrderMapperPersonalDataTest {

    @Test
    void osNaoExpoeDadosPessoaisDoTecnicoNemDoResponsavelPeloBem() {
        SectorMapper sectorMapper = mock(SectorMapper.class);
        ServiceOrderMapper mapper = new ServiceOrderMapper(
                new UserMapper(), new AssetMapper(sectorMapper, null, new EmployeeMapper()), sectorMapper);
        Employee responsavel = Employee.builder().id(1L).name("Cláudia").cpf("900.000.001-01")
                .registrationNumber("MAT-77").email("claudia@x.com").phone("88911112222").build();
        User tecnico = User.builder().id(2L).name("Marcos").email("marcos@x.com").phone("88933334444")
                .role(Role.TECHNICIAN).build();
        ServiceOrder so = ServiceOrder.builder().id(3L).requester(User.builder().id(4L).name("Paulo").build())
                .technician(tecnico).asset(Asset.builder().id(5L).responsible(responsavel).build()).build();

        var dto = mapper.toDTO(so);

        assertThat(dto.technician().name()).isEqualTo("Marcos");
        assertThat(dto.asset().responsible().name()).isEqualTo("Cláudia");
        assertThat(dto.toString()).doesNotContain(
                "900.000.001-01", "MAT-77", "claudia@x.com", "88911112222", "marcos@x.com", "88933334444");
    }
}
