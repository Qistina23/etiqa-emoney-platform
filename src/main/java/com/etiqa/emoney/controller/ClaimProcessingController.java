
package com.etiqa.emoney.controller;

import com.etiqa.emoney.model.Claim;
import com.etiqa.emoney.model.ClaimProcessingHistory;
import com.etiqa.emoney.repository.ClaimRepository;
import com.etiqa.emoney.service.ClaimReviewService;
import com.etiqa.emoney.service.ClaimProcessingHistoryService;

import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@Controller
public class ClaimProcessingController {

    private final ClaimRepository claimRepository;
    private final ClaimReviewService claimReviewService;
    private final ClaimProcessingHistoryService historyService;

    public ClaimProcessingController(
            ClaimRepository claimRepository,
            ClaimReviewService claimReviewService,
            ClaimProcessingHistoryService historyService) {

        this.claimRepository = claimRepository;
        this.claimReviewService = claimReviewService;
        this.historyService = historyService;
    }

    // CLAIM PROCESSING DASHBOARD
    @GetMapping("/claims/processing")
    public String showProcessingDashboard(Model model) {

        model.addAttribute("totalClaims", claimRepository.count());

        model.addAttribute("pendingClaims",
                claimRepository.countByStatus("PENDING"));

        model.addAttribute("underReviewClaims",
                claimRepository.countByStatus("UNDER_REVIEW"));

        model.addAttribute("approvedClaims",
                claimRepository.countByStatus("APPROVED"));

        model.addAttribute("rejectedClaims",
                claimRepository.countByStatus("REJECTED"));

        return "claims/processing-dashboard";
    }

    // CLAIM LIST WITH SEARCH AND FILTER
    @GetMapping("/claims/list")
    public String showClaimList(
            @RequestParam(required = false, defaultValue = "") String search,
            @RequestParam(required = false, defaultValue = "ALL") String status,
            Model model) {

        String keyword = search.trim().toLowerCase();

        List<Claim> claims = claimRepository.findAll().stream()

                .filter(claim ->
                        keyword.isEmpty()
                        || (claim.getClaimReference() != null
                        && claim.getClaimReference().toLowerCase().contains(keyword))
                        || (claim.getPolicyNumber() != null
                        && claim.getPolicyNumber().toLowerCase().contains(keyword))
                )

                .filter(claim ->
                        status.equalsIgnoreCase("ALL")
                        || claim.getStatus().equalsIgnoreCase(status)
                )

                .toList();

        model.addAttribute("claims", claims);
        model.addAttribute("search", search);
        model.addAttribute("selectedStatus", status);

        return "claims/claim-list";
    }

    // CLAIM DETAILS WITH PROCESSING HISTORY
    @GetMapping("/claims/details/{id}")
    public String showClaimDetails(
            @PathVariable Long id,
            Model model) {

        Claim claim = claimRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException("Invalid claim ID: " + id));

        List<ClaimProcessingHistory> history =
                historyService.getClaimHistory(id);

        model.addAttribute("claim", claim);
        model.addAttribute("history", history);

        return "claims/claim-details";
    }

    // UPDATE CLAIM STATUS AND RECORD HISTORY
    @PostMapping("/claims/update-status")
    @Transactional
    public String updateClaimStatus(
            @RequestParam Long id,
            @RequestParam String status) {

        Claim claim = claimRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException("Invalid claim ID: " + id));

        if (!status.equals("PENDING")
                && !status.equals("UNDER_REVIEW")
                && !status.equals("APPROVED")
                && !status.equals("REJECTED")) {

            throw new IllegalArgumentException("Invalid claim status");
        }

        String previousStatus = claim.getStatus();

        claim.setStatus(status);
        claimRepository.save(claim);

        if (!status.equals(previousStatus)) {
            historyService.recordHistory(
                    claim,
                    previousStatus,
                    status,
                    "STATUS_UPDATED",
                    "Claim status updated."
            );
        }

        return "redirect:/claims/details/" + id;
    }

    // SUBMIT CLAIM REVIEW
    @PostMapping("/claims/review")
    public String submitClaimReview(
            @RequestParam Long id,
            @RequestParam String reviewRemarks,
            @RequestParam String status) {

        claimReviewService.reviewClaim(id, reviewRemarks, status);

        return "redirect:/claims/details/" + id;
    }

}
