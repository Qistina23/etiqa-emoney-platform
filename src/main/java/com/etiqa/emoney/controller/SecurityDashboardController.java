package com.etiqa.emoney.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;

@Controller
public class SecurityDashboardController {

    // --- Root URL redirects straight to Login ---
    @GetMapping("/")
    public String rootRedirect() {
        return "redirect:/login";
    }

    // --- UC003: Show Login Page ---
    @GetMapping("/login")
    public String showLoginPage() {
        return "login"; // maps to src/main/resources/templates/login.html
    }

    // --- UC003: Process Login & Forward to UC004 (2FA) ---
    @PostMapping("/login")
    public String processLogin(@RequestParam("username") String username,
                               @RequestParam("password") String password,
                               HttpSession session,
                               Model model) {
        // Sprint 1 Mock Credentials (In Sprint 2, validate against MySQL User DAO)
        if ("nurin".equalsIgnoreCase(username.trim()) && "etiqa123".equals(password)) {
            session.setAttribute("pendingUser", "Nurin Qistina");
            session.setAttribute("is2faVerified", false); // Still requires UC004 2FA!
            return "redirect:/verify-2fa";
        } else {
            model.addAttribute("error", "Invalid username or password. Demo login: nurin / etiqa123");
            return "login";
        }
    }

    // --- UC004: Show 2FA Verification Page ---
    @GetMapping("/verify-2fa")
    public String show2faPage() {
        return "verify-2fa"; // maps to src/main/resources/templates/verify-2fa.html
    }

    // --- UC004: Verify OTP ---
    @PostMapping("/verify-2fa")
    public String process2fa(@RequestParam("otp") String otp,
                             HttpSession session,
                             Model model) {
        // Sprint 1 Mock OTP: "123456" (In Sprint 2, replace with real generated OTP)
        if ("123456".equals(otp.trim())) {
            session.setAttribute("is2faVerified", true);
            session.setAttribute("customerName", "Nurin Qistina");
            return "redirect:/dashboard";
        } else {
            model.addAttribute("error", "Invalid 6-digit OTP. Try 123456 for Sprint 1 demo.");
            return "verify-2fa";
        }
    }

    // --- UC005: View Dashboard (Protected against MC001 Bypass Login) ---
    @GetMapping("/dashboard")
    public String showDashboard(HttpSession session, Model model) {
        // MC001 Mitigation: Block direct URL access if 2FA is not verified
        Boolean isVerified = (Boolean) session.getAttribute("is2faVerified");
        if (isVerified == null || !isVerified) {
            return "redirect:/verify-2fa?unauthorized=true";
        }

        // Sprint 1 Dummy Data matching your wireframe
        model.addAttribute("customerName", "Qistina Nurin");
        model.addAttribute("planName", "Takaful-i");
        model.addAttribute("accountNo", "67 2306036 7");
        model.addAttribute("currentBalance", "1,250.86");
        model.addAttribute("pendingPayout", "300");

        List<Map<String, String>> transactions = List.of(
            Map.of("type", "reinvest", "date", "Thu, 15 Jan 2026", "ref", "542976455", "amount", "-RM300"),
            Map.of("type", "donate",   "date", "Fri, 09 Jan 2026", "ref", "873158911", "amount", "-RM180"),
            Map.of("type", "withdraw", "date", "Wed, 24 Dec 2025", "ref", "983574978", "amount", "-RM100"),
            Map.of("type", "reinvest", "date", "Thu, 15 Dec 2025", "ref", "524795610", "amount", "-RM300"),
            Map.of("type", "donate",   "date", "Mon, 01 Dec 2025", "ref", "238749012", "amount", "-RM200")
        );
        model.addAttribute("transactions", transactions);

        return "dashboard"; // maps to src/main/resources/templates/dashboard.html
    }

    // --- Logout (Clears Session) ---
    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/login?logout=true";
    }
}