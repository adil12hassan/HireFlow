package tech.arqyon.hireflow.company;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CompanyMemberRepository
        extends JpaRepository<CompanyMember, CompanyMember.Id> {

    Optional<CompanyMember> findByIdCompanyIdAndIdProfileId(
        UUID companyId, UUID profileId);

    List<CompanyMember> findByIdProfileId(UUID profileId);

    List<CompanyMember> findByIdCompanyId(UUID companyId);

    long countByIdCompanyIdAndRole(UUID companyId, String role);
}
