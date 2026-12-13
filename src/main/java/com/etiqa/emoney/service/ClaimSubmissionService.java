
package com.etiqa.emoney.service;

import com.etiqa.emoney.model.Claim;
import com.etiqa.emoney.repository.ClaimRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class ClaimSubmissionService {

    private final ClaimRepository claimRepository;
    private final FraudDetectionService fraudDetectionService;
    private final ClaimProcessingHistoryService historyService;

    public ClaimSubmissionService(
        ClaimRepository claimRepository,
        FraudDetectionService fraudDetectionService,
        ClaimProcessingHistoryService historyService) {

    this.claimRepository = claimRepository;
    this.fraudDetectionService = fraudDetectionService;
    this.historyService = historyService;
}
    @Transactional

    public Claim submitClaim(
            String claimCategory,
            String policyNumber,
            LocalDate incidentDate,
            String claimDescription,
            BigDecimal claimAmount,
            String supportingDocumentNames) {

        Claim claim = new Claim();

        String reference = "ETQ-" +
                UUID.randomUUID().toString()
                        .substring(0, 8).toUpperCase();

        // Assign claim information.
        claim.setClaimReference(reference);
        claim.setClaimCategory(claimCategory);
        claim.setPolicyNumber(policyNumber);
        claim.setIncidentDate(incidentDate);
        claim.setClaimDescription(claimDescription);
        claim.setClaimAmount(claimAmount);
        claim.setSubmittedAt(LocalDateTime.now());
        claim.setSupportingDocumentNames(supportingDocumentNames);

        // Perform fraud detection.
        String fraudReason = fraudDetectionService.detectFraud(
                policyNumber,
                claimCategory,
                claimAmount,
                incidentDate
        );

        boolean flagged = fraudReason != null;

        claim.setFraudFlag(flagged);
        claim.setFraudReason(fraudReason);

        // Assign status based on fraud detection result.
        if (flagged) {
            claim.setStatus("UNDER_REVIEW");
        } else {
            claim.setStatus("PENDING");
        }

        // Save claim into database.
Claim savedClaim = claimRepository.save(claim);

// Record initial claim submission in processing history.
historyService.recordHistory(
        savedClaim,
        null,
        savedClaim.getStatus(),
        "CLAIM_SUBMITTED",
        "Claim submitted successfully."
);

return savedClaim;
    }
}
