package com.paylink.wallet.repo;

import com.paylink.wallet.domain.Wallet;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WalletRepository extends JpaRepository<Wallet, UUID> {

    Optional<Wallet> findByUserId(UUID userId);

    /**
     * SELECT ... FOR UPDATE on the wallet row. Every money movement uses this, so two concurrent
     * payments from one wallet run one after the other and the balance never goes negative
     * (Hard Case 4).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from Wallet w where w.userId = :userId")
    Optional<Wallet> findByUserIdForUpdate(@Param("userId") UUID userId);

    /** Locks several wallets in a fixed (user id) order so two captures cannot deadlock. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from Wallet w where w.userId in :userIds order by w.userId")
    List<Wallet> findByUserIdInForUpdate(@Param("userIds") Collection<UUID> userIds);
}
