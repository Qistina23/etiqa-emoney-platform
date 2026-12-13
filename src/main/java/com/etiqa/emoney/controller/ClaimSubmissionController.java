
package com.etiqa.emoney.controller;

import com.etiqa.emoney.model.Claim;
import com.etiqa.emoney.service.ClaimSubmissionService;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Controller
public class ClaimSubmissionController {

    private static final Set<String> VALID_CATEGORIES = Set.of(
            "Medical",
            "Accident",
            "Critical Illness",
            "Death",
            "Other"
    );

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "pdf", "jpg", "jpeg", "png"
    );

    private static final long MAX_FILE_SIZE = 5 * 1024 * 1024;
    private static final int MAX_FILES = 5;

    private final ClaimSubmissionService claimSubmissionService;

    public ClaimSubmissionController(
            ClaimSubmissionService claimSubmissionService) {
        this.claimSubmissionService = claimSubmissionService;
    }

    // Display Claim Submission Page
    @GetMapping("/claims/submit")
    public String showClaimSubmissionPage() {
        return "claims/submission";
    }

    // Process Claim Submission
    @PostMapping("/claims/submit")
    public String processClaimSubmission(
            @RequestParam("claimCategory") String claimCategory,
            @RequestParam("policyNumber") String policyNumber,
            @RequestParam("incidentDate") String incidentDate,
            @RequestParam("claimDescription") String claimDescription,
            @RequestParam("claimAmount") String claimAmount,
            @RequestParam(value = "supportingDocuments", required = false)
            MultipartFile[] supportingDocuments,
            Model model) {

        // 1. Check required fields
        if (claimCategory.isBlank()
                || policyNumber.isBlank()
                || incidentDate.isBlank()
                || claimDescription.isBlank()
                || claimAmount.isBlank()) {

            model.addAttribute("errorMessage",
                    "Please complete all required fields.");
            return "claims/submission";
        }

        // 2. Validate claim category
        if (!VALID_CATEGORIES.contains(claimCategory)) {
            model.addAttribute("errorMessage",
                    "Please select a valid claim category.");
            return "claims/submission";
        }

        // 3. Validate policy number
        if (policyNumber.trim().length() < 3) {
            model.addAttribute("errorMessage",
                    "Please enter a valid policy number.");
            return "claims/submission";
        }

        // 4. Validate incident date
        LocalDate parsedIncidentDate;

        try {
            parsedIncidentDate = LocalDate.parse(incidentDate);

            if (parsedIncidentDate.isAfter(LocalDate.now())) {
                model.addAttribute("errorMessage",
                        "Incident date cannot be in the future.");
                return "claims/submission";
            }

        } catch (Exception e) {
            model.addAttribute("errorMessage",
                    "Please enter a valid incident date.");
            return "claims/submission";
        }

        // 5. Validate claim description
        if (claimDescription.trim().length() < 10
                || claimDescription.trim().length() > 1000) {

            model.addAttribute("errorMessage",
                    "Claim description must be between 10 and 1000 characters.");
            return "claims/submission";
        }

        // 6. Validate claim amount
        BigDecimal amount;

        try {
            amount = new BigDecimal(claimAmount);

            if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                model.addAttribute("errorMessage",
                        "Claim amount must be greater than RM0.");
                return "claims/submission";
            }

        } catch (NumberFormatException e) {
            model.addAttribute("errorMessage",
                    "Please enter a valid claim amount.");
            return "claims/submission";
        }

        // 7. Validate uploaded documents
        List<MultipartFile> validFiles = new ArrayList<>();

        if (supportingDocuments != null) {

            for (MultipartFile file : supportingDocuments) {

                if (file == null || file.isEmpty()) {
                    continue;
                }

                validFiles.add(file);

                if (file.getSize() > MAX_FILE_SIZE) {
                    model.addAttribute("errorMessage",
                            "Each document must not exceed 5 MB.");
                    return "claims/submission";
                }

                String originalName = file.getOriginalFilename();

                if (originalName == null || !originalName.contains(".")) {
                    model.addAttribute("errorMessage",
                            "One of the uploaded files has an invalid filename.");
                    return "claims/submission";
                }

                String extension = originalName.substring(
                        originalName.lastIndexOf(".") + 1
                ).toLowerCase();

                if (!ALLOWED_EXTENSIONS.contains(extension)) {
                    model.addAttribute("errorMessage",
                            "Only PDF, JPG, JPEG and PNG files are allowed.");
                    return "claims/submission";
                }
            }
        }

        if (validFiles.size() > MAX_FILES) {
            model.addAttribute("errorMessage",
                    "You can upload a maximum of 5 documents.");
            return "claims/submission";
        }

        // 8. Save uploaded documents
        List<String> savedFileNames = new ArrayList<>();

        try {
            Path uploadDirectory = Path.of("uploads", "claims");
            Files.createDirectories(uploadDirectory);

            for (MultipartFile file : validFiles) {

                String originalName = file.getOriginalFilename();

                String extension = originalName.substring(
                        originalName.lastIndexOf(".") + 1
                ).toLowerCase();

                String uniqueFileName =
                        UUID.randomUUID() + "." + extension;

                Path destination = uploadDirectory.resolve(uniqueFileName);

                Files.copy(file.getInputStream(), destination);

                savedFileNames.add(uniqueFileName);
            }

        } catch (IOException e) {
            model.addAttribute("errorMessage",
                    "Unable to save uploaded documents. Please try again.");
            return "claims/submission";
        }

        // 9. Save claim record into database
        try {

            String documentNames = String.join(",", savedFileNames);

            Claim savedClaim = claimSubmissionService.submitClaim(
                    claimCategory,
                    policyNumber.trim(),
                    parsedIncidentDate,
                    claimDescription.trim(),
                    amount,
                    documentNames
            );

            // 10. Display successful submission
            model.addAttribute("successMessage",
                    "Your claim has been submitted successfully!");

            model.addAttribute("claimReference",
                    savedClaim.getClaimReference());

            model.addAttribute("claimStatus",
                    savedClaim.getStatus());

            model.addAttribute("fraudFlag",
                    savedClaim.isFraudFlag());

            model.addAttribute("fraudReason",
                    savedClaim.getFraudReason());

            model.addAttribute("uploadedDocumentCount",
                    savedFileNames.size());

            return "claims/submission";

        } catch (Exception e) {

            model.addAttribute("errorMessage",
                    "Unable to save your claim. Please check the database connection and try again.");

            return "claims/submission";
        }
    }
}
