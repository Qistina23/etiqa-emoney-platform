package com.etiqa.emoney.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;

@Controller
public class SecurityDashboardController {

    // Root URL redirects to Login
    @GetMapping("/")
    public String rootRedirect() {
        return "redirect:/login";
    }

    // Show Login Page
    @GetMapping("/login")
    public String showLoginPage() {
        return "login"; // maps to templates/login.html
    }

    // Process Login -> Redirect straight to Dashboard for Phase 1
    @PostMapping("/login")
    public String processLogin(@RequestParam("username") String username,
                                @RequestParam("password") String password,
                                Model model) {
        if ("ahmad".equalsIgnoreCase(username.trim()) && "etiqa123".equals(password)) {
            return "redirect:/dashboard";
        } else {
            model.addAttribute("error", "Invalid username or password. Demo login: ahmad / etiqa123");
            return "login";
        }
    }

    // UC005: View Dashboard
    @GetMapping("/dashboard")
    public String showDashboard(Model model) {
        model.addAttribute("customerName", "Ahmad Ali");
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

        return "dashboard"; // maps to templates/dashboard.html
    }

    // Logout
    @GetMapping("/logout")
    public String logout() {
        return "redirect:/login?logout=true";
    }
}