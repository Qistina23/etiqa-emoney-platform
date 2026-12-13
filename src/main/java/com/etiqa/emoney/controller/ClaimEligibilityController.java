
package com.etiqa.emoney.controller;

import com.etiqa.emoney.service.ClaimEligibilityService;
import com.etiqa.emoney.service.ClaimEligibilityService.EligibilityResult;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.time.LocalDate;

@Controller
public class ClaimEligibilityController {

    private final ClaimEligibilityService eligibilityService;

    public ClaimEligibilityController(
            ClaimEligibilityService eligibilityService) {
        this.eligibilityService = eligibilityService;
    }

    @GetMapping("/claims/eligibility")
    public String showEligibilityPage() {
        return "claims/eligibility";
    }

    @PostMapping("/claims/eligibility")
    public String checkEligibility(
            @RequestParam(required = false) String policyNumber,
            @RequestParam(required = false) String claimCategory,
            @RequestParam(required = false) String incidentDate,
            @RequestParam(required = false) String claimAmount,
            Model model) {

        model.addAttribute("policyNumber", policyNumber);
        model.addAttribute("claimCategory", claimCategory);
        model.addAttribute("incidentDate", incidentDate);
        model.addAttribute("claimAmount", claimAmount);

        try {
            if (incidentDate == null || incidentDate.isBlank()
                    || claimAmount == null || claimAmount.isBlank()) {
                throw new IllegalArgumentException("Missing information");
            }

            LocalDate parsedDate = LocalDate.parse(incidentDate);
            BigDecimal parsedAmount = new BigDecimal(claimAmount);

            EligibilityResult result =
                    eligibilityService.verifyEligibility(
                            policyNumber,
                            claimCategory,
                            parsedDate,
                            parsedAmount
                    );

            model.addAttribute("resultStatus", result.getStatus());
            model.addAttribute("resultMessage", result.getMessage());

        } catch (Exception e) {

            model.addAttribute(
                    "resultStatus",
                    "INVALID INFORMATION"
            );

            model.addAttribute(
                    "resultMessage",
                    "Please enter a valid incident date and claim amount."
            );
        }

        return "claims/eligibility";
    }
}
