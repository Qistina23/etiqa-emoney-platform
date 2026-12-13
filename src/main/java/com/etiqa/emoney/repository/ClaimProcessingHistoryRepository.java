
package com.etiqa.emoney.repository;

import com.etiqa.emoney.model.ClaimProcessingHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ClaimProcessingHistoryRepository
        extends JpaRepository<ClaimProcessingHistory, Long> {

    List<ClaimProcessingHistory> findByClaimIdOrderByChangedAtDesc(Long claimId);
}
