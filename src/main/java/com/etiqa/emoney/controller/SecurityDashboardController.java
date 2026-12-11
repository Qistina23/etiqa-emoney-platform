package com.etiqa.emoney.controller;

import com.etiqa.emoney.model.PayoutTransaction;
import com.etiqa.emoney.model.User;
import com.etiqa.emoney.repository.PayoutTransactionRepository;
import com.etiqa.emoney.repository.UserRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Optional;

@Controller
public class SecurityDashboardController {

    @Autowired
    private UserRepository userRepo;

    @Autowired
    private PayoutTransactionRepository payoutTxRepo;

    @GetMapping("/")
    public String rootRedirect() {
        return "redirect:/login";
    }

    @GetMapping("/login")
    public String showLoginPage() {
        return "login";
    }

    @PostMapping("/login")
    public String processLogin(@RequestParam("username") String username,
                                @RequestParam("password") String password,
                                Model model) {
        Optional<User> userOpt = userRepo.findByUsername(username.trim());

        if (userOpt.isPresent() && userOpt.get().getPassword().equals(password)) {
            return "redirect:/dashboard";
        } else {
            model.addAttribute("error", "Invalid username or password. Demo login: ahmad / etiqa123");
            return "login";
        }
    }

    @GetMapping("/dashboard")
    public String showDashboard(Model model) {
        Optional<User> userOpt = userRepo.findByUsername("ahmad");

        if (userOpt.isPresent()) {
            User user = userOpt.get();
            model.addAttribute("customerName", user.getFullName());
            model.addAttribute("planName", user.getPlanName());
            model.addAttribute("accountNo", user.getAccountNo());
            model.addAttribute("currentBalance", String.format("%,.2f", user.getCurrentBalance()));
            model.addAttribute("pendingPayout", String.format("%,.0f", user.getPendingPayout()));
        }

        List<PayoutTransaction> transactions = payoutTxRepo.findByUsernameOrderByIdDesc("ahmad");
        model.addAttribute("transactions", transactions);

        return "dashboard";
    }

    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/login?logout=true";
    }
}