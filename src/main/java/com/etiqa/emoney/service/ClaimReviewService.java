
package com.etiqa.emoney.service;

import com.etiqa.emoney.model.Claim;
import com.etiqa.emoney.repository.ClaimRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Set;

@Service
public class ClaimReviewService {

    private final ClaimRepository claimRepository;
    private final ClaimProcessingHistoryService historyService;

    private static final Set<String> VALID_STATUSES = Set.of(
            "PENDING",
            "UNDER_REVIEW",
            "APPROVED",
            "REJECTED"
    );

    public ClaimReviewService(
            ClaimRepository claimRepository,
            ClaimProcessingHistoryService historyService) {

        this.claimRepository = claimRepository;
        this.historyService = historyService;
    }

    @Transactional
    public void reviewClaim(Long id, String remarks, String status) {

        Claim claim = claimRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException("Claim not found"));

        if (remarks == null || remarks.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Review remarks cannot be empty");
        }

        if (status == null || !VALID_STATUSES.contains(status)) {
            throw new IllegalArgumentException(
                    "Invalid claim status");
        }

        String previousStatus = claim.getStatus();

        // Update claim review information
        claim.setReviewRemarks(remarks.trim());
        claim.setReviewedAt(LocalDateTime.now());
        claim.setStatus(status);

        // Save updated claim
        claimRepository.save(claim);

        // Record processing history
        String actionType;

        if ("APPROVED".equals(status)) {
            actionType = "CLAIM_APPROVED";
        } else if ("REJECTED".equals(status)) {
            actionType = "CLAIM_REJECTED";
        } else {
            actionType = "CLAIM_REVIEWED";
        }

        historyService.recordHistory(
                claim,
                previousStatus,
                status,
                actionType,
                remarks.trim()
        );
    }
}
