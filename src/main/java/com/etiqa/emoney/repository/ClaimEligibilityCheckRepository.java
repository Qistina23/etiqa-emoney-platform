
package com.etiqa.emoney.repository;

import com.etiqa.emoney.model.ClaimEligibilityCheck;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClaimEligibilityCheckRepository
        extends JpaRepository<ClaimEligibilityCheck, Long> {
}
