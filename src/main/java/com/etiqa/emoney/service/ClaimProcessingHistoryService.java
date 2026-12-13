
package com.etiqa.emoney.service;

import com.etiqa.emoney.model.Claim;
import com.etiqa.emoney.model.ClaimProcessingHistory;
import com.etiqa.emoney.repository.ClaimProcessingHistoryRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ClaimProcessingHistoryService {
    public List<ClaimProcessingHistory> getClaimHistory(Long claimId) {
    return historyRepository.findByClaimIdOrderByChangedAtDesc(claimId);
}

    private final ClaimProcessingHistoryRepository historyRepository;

    public ClaimProcessingHistoryService(
            ClaimProcessingHistoryRepository historyRepository) {

        this.historyRepository = historyRepository;
    }

    @Transactional
    public void recordHistory(
            Claim claim,
            String previousStatus,
            String newStatus,
            String actionType,
            String remarks) {

        ClaimProcessingHistory history = new ClaimProcessingHistory();

        history.setClaim(claim);
        history.setPreviousStatus(previousStatus);
        history.setNewStatus(newStatus);
        history.setActionType(actionType);
        history.setRemarks(remarks);
        history.setChangedAt(LocalDateTime.now());

        historyRepository.save(history);
    }
}
