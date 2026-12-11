package com.etiqa.emoney.config;

import com.etiqa.emoney.model.User;
import com.etiqa.emoney.model.PayoutTransaction;
import com.etiqa.emoney.repository.UserRepository;
import com.etiqa.emoney.repository.PayoutTransactionRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DataSeeder {

    @Bean
    CommandLineRunner initDatabase(UserRepository userRepo, PayoutTransactionRepository txRepo) {
        return args -> {
            if (userRepo.findByUsername("ahmad").isEmpty()) {
                User user = new User();
                user.setUsername("ahmad");
                user.setPassword("etiqa123");
                user.setFullName("Ahmad Ali");
                user.setPlanName("Takaful-i");
                user.setAccountNo("67 2306036 7");
                user.setCurrentBalance(1250.86);
                user.setPendingPayout(300.00);
                userRepo.save(user);

                createTx(txRepo, "ahmad", "reinvest", "Thu, 15 Jan 2026", "542976455", "-RM300");
                createTx(txRepo, "ahmad", "donate", "Fri, 09 Jan 2026", "873158911", "-RM180");
                createTx(txRepo, "ahmad", "withdraw", "Wed, 24 Dec 2025", "983574978", "-RM100");
                createTx(txRepo, "ahmad", "reinvest", "Thu, 15 Dec 2025", "524795610", "-RM300");
                createTx(txRepo, "ahmad", "donate", "Mon, 01 Dec 2025", "238749012", "-RM200");

                System.out.println("✅ Database seeded successfully with Ahmad Ali's data!");
            }
        };
    }

    private void createTx(PayoutTransactionRepository repo, String username, String type, String date, String ref, String amount) {
        PayoutTransaction tx = new PayoutTransaction();
        tx.setUsername(username);
        tx.setType(type);
        tx.setTxDate(date);
        tx.setTxRef(ref);
        tx.setAmount(amount);
        repo.save(tx);
    }
}