package com.paylink.wallet.repo;

import com.paylink.wallet.domain.AccountBlockHistory;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BlockHistoryRepository extends JpaRepository<AccountBlockHistory, UUID> {

    List<AccountBlockHistory> findByUserIdAndUnblockedAtIsNull(UUID userId);
}
