
package com.etiqa.emoney.repository;

import com.etiqa.emoney.model.Claim;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ClaimRepository extends JpaRepository<Claim, Long> {

    Optional<Claim> findByClaimReference(String claimReference);

    Optional<Claim> findByPolicyNumberOrderBySubmittedAtDesc(
            String policyNumber
    );

    boolean existsByPolicyNumberAndClaimCategory(
            String policyNumber,
            String claimCategory
    );

    // Count claims according to their processing status
    long countByStatus(String status);
}
