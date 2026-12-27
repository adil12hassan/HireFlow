package tech.arqyon.hireflow.company;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.company.CompanyDtos.UpdateMemberRequest;
import tech.arqyon.hireflow.identity.ProfileRepository;
import tech.arqyon.hireflow.identity.SlugGenerator;

class CompanyServiceTest {

    private final CompanyRepository companies =
        mock(CompanyRepository.class);
    private final CompanyMemberRepository members =
        mock(CompanyMemberRepository.class);
    private final ProfileRepository profiles =
        mock(ProfileRepository.class);
    private final CompanyService service = new CompanyService(
        companies, members, profiles, new SlugGenerator());

    private final UUID ownerId = UUID.randomUUID();
    private final UUID companyId = UUID.randomUUID();

    private Company company() throws Exception {
        Company company = new Company("arqyon-tech", "ARQYON Tech");
        Field id = Company.class.getDeclaredField("id");
        id.setAccessible(true);
        id.set(company, companyId);
        return company;
    }

    private void soleOwner() throws Exception {
        when(profiles.existsById(ownerId)).thenReturn(true);
        when(companies.findById(companyId))
            .thenReturn(Optional.of(company()));
        when(members.findByIdCompanyIdAndIdProfileId(companyId, ownerId))
            .thenReturn(Optional.of(
                new CompanyMember(companyId, ownerId, "owner")));
        when(members.countByIdCompanyIdAndRole(companyId, "owner"))
            .thenReturn(1L);
    }

    @Test
    void lastOwnerCannotBeDemoted() throws Exception {
        soleOwner();

        assertThatThrownBy(() -> service.updateMember(ownerId, companyId,
                ownerId, new UpdateMemberRequest("editor")))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException api = (ApiException) error;
                assertThat(api.status()).isEqualTo(HttpStatus.CONFLICT);
                assertThat(api.code()).isEqualTo("last_owner");
            });
    }

    @Test
    void lastOwnerCannotBeRemoved() throws Exception {
        soleOwner();

        assertThatThrownBy(() ->
                service.removeMember(ownerId, companyId, ownerId))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException api = (ApiException) error;
                assertThat(api.status()).isEqualTo(HttpStatus.CONFLICT);
                assertThat(api.code()).isEqualTo("last_owner");
            });
    }
}
