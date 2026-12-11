package com.etiqa.emoney.service;

import com.etiqa.emoney.model.Card;
import com.etiqa.emoney.model.TopUpTransaction;
import com.etiqa.emoney.model.User;
import com.etiqa.emoney.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class WalletService {

    public static final BigDecimal MIN_TOPUP = new BigDecimal("10");
    public static final BigDecimal MAX_TOPUP = new BigDecimal("5000");

    private final UserRepository userRepo;
    private final List<TopUpTransaction> history = new ArrayList<>();

    public WalletService(UserRepository userRepo) {
        this.userRepo = userRepo;
    }

    // 1. Fetch the balance from SQLite
    public synchronized BigDecimal getBalance() {
        return userRepo.findByUsername("ahmad")
                .map(user -> BigDecimal.valueOf(user.getCurrentBalance()))
                .orElse(new BigDecimal("0.00"));
    }

    public String validateAmount(BigDecimal amount) {
        if (amount == null) return "Enter a valid amount.";
        if (amount.scale() > 2) return "Amount can have at most 2 decimal places.";
        if (amount.compareTo(MIN_TOPUP) < 0) return "Minimum top up is RM " + MIN_TOPUP + ".";
        if (amount.compareTo(MAX_TOPUP) > 0) return "Maximum top up per transaction is RM " + MAX_TOPUP + ".";
        return null;
    }

    // 2. Update the database when a top-up happens
    public synchronized TopUpTransaction topUp(BigDecimal amount, Card card) {
        BigDecimal value = amount.setScale(2, RoundingMode.HALF_UP);
        
        // Fetch user, update their balance, and save to DB
        Optional<User> userOpt = userRepo.findByUsername("ahmad");
        if (userOpt.isPresent()) {
            User user = userOpt.get();
            user.setCurrentBalance(user.getCurrentBalance() + value.doubleValue());
            userRepo.save(user);
        }

        String ref = String.valueOf(ThreadLocalRandom.current().nextLong(100_000_000L, 1_000_000_000L));
        TopUpTransaction tx = new TopUpTransaction(ref, value, card.getLabel(), LocalDateTime.now(), "Successful");
        history.add(tx);
        return tx;
    }

    public synchronized List<TopUpTransaction> getHistory() {
        List<TopUpTransaction> copy = new ArrayList<>(history);
        Collections.reverse(copy); // newest first
        return copy;
    }

    public synchronized Optional<TopUpTransaction> findByRef(String ref) {
        return history.stream().filter(t -> t.getRef().equals(ref)).findFirst();
    }
}