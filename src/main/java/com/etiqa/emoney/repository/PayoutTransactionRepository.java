package com.etiqa.emoney.repository;

import com.etiqa.emoney.model.PayoutTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PayoutTransactionRepository extends JpaRepository<PayoutTransaction, Long> {
    List<PayoutTransaction> findByUsernameOrderByIdDesc(String username);
    
    List<PayoutTransaction> findByUsernameAndTypeOrderByIdDesc(String username, String type);
}