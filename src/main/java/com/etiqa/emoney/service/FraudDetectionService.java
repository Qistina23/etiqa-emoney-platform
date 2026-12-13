
package com.etiqa.emoney.service;

import com.etiqa.emoney.repository.ClaimRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;

@Service
public class FraudDetectionService {

    private static final BigDecimal HIGH_CLAIM_AMOUNT =
            new BigDecimal("20000");

    private final ClaimRepository claimRepository;

    public FraudDetectionService(ClaimRepository claimRepository) {
        this.claimRepository = claimRepository;
    }

    public String detectFraud(
            String policyNumber,
            String claimCategory,
            BigDecimal claimAmount,
            LocalDate incidentDate) {

        StringBuilder reasons = new StringBuilder();

        // Check 1: High claim amount
        if (claimAmount != null
                && claimAmount.compareTo(HIGH_CLAIM_AMOUNT) > 0) {

            reasons.append(
                    "Claim amount exceeds the sample RM20,000 threshold. "
            );
        }

        // Check 2: Duplicate claim
        if (policyNumber != null && claimCategory != null
                && !policyNumber.isBlank()
                && !claimCategory.isBlank()) {

            boolean previousClaim =
                    claimRepository.existsByPolicyNumberAndClaimCategory(
                            policyNumber,
                            claimCategory
                    );

            if (previousClaim) {
                reasons.append(
                        "A previous claim exists under the same policy number and category. "
                );
            }
        }

        // Check 3: Future incident date
        if (incidentDate != null
                && incidentDate.isAfter(LocalDate.now())) {

            reasons.append(
                    "Incident date is in the future and requires verification. "
            );
        }

        if (reasons.length() > 0) {
            return reasons.toString().trim();
        }

        return null;
    }
}
