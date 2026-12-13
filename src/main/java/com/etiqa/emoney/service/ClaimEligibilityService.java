
package com.etiqa.emoney.service;

import com.etiqa.emoney.model.ClaimEligibilityCheck;
import com.etiqa.emoney.repository.ClaimEligibilityCheckRepository;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;

@Service
public class ClaimEligibilityService {

    private static final Set<String> VALID_CATEGORIES = Set.of(
            "Medical",
            "Accident",
            "Critical Illness",
            "Death",
            "Other"
    );

    private final ClaimEligibilityCheckRepository eligibilityRepository;

    public ClaimEligibilityService(
            ClaimEligibilityCheckRepository eligibilityRepository) {
        this.eligibilityRepository = eligibilityRepository;
    }

    public EligibilityResult verifyEligibility(
            String policyNumber,
            String claimCategory,
            LocalDate incidentDate,
            BigDecimal claimAmount) {

        String status;
        String message;

        if (policyNumber == null || policyNumber.trim().length() < 3) {
            status = "INVALID INFORMATION";
            message = "Please enter a valid policy number.";

        } else if (claimCategory == null ||
                !VALID_CATEGORIES.contains(claimCategory)) {
            status = "INVALID INFORMATION";
            message = "Please select a valid claim category.";

        } else if (incidentDate == null) {
            status = "INVALID INFORMATION";
            message = "Please provide the incident date.";

        } else if (incidentDate.isAfter(LocalDate.now())) {
            status = "NOT ELIGIBLE";
            message = "The incident date cannot be in the future.";

        } else if (claimAmount == null ||
                claimAmount.compareTo(BigDecimal.ZERO) <= 0) {
            status = "INVALID INFORMATION";
            message = "The claim amount must be greater than RM 0.00.";

        } else if (claimCategory.equals("Other") ||
                claimAmount.compareTo(new BigDecimal("10000")) > 0) {
            status = "REQUIRES FURTHER REVIEW";
            message = "Your claim requires additional review before its eligibility can be confirmed.";

        } else {
            status = "PRELIMINARILY ELIGIBLE";
            message = "Your information passed the sample eligibility checks. Actual policy coverage and validity must still be verified.";
        }

        // Save eligibility check into MySQL
        ClaimEligibilityCheck check = new ClaimEligibilityCheck();

        check.setPolicyNumber(policyNumber);
        check.setClaimCategory(claimCategory);
        check.setIncidentDate(incidentDate);
        check.setClaimAmount(claimAmount);
        check.setEligibilityStatus(status);
        check.setEligibilityMessage(message);
        check.setCheckedAt(LocalDateTime.now());

        eligibilityRepository.save(check);

        return new EligibilityResult(status, message);
    }

    public static class EligibilityResult {

        private final String status;
        private final String message;

        public EligibilityResult(String status, String message) {
            this.status = status;
            this.message = message;
        }

        public String getStatus() {
            return status;
        }

        public String getMessage() {
            return message;
        }
    }
}
