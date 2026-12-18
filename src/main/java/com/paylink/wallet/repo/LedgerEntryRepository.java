package com.paylink.wallet.repo;

import com.paylink.shared.contract.LedgerBucket;
import com.paylink.shared.contract.LedgerDirection;
import com.paylink.shared.contract.LedgerReferenceType;
import com.paylink.wallet.domain.LedgerEntry;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Deliberately NOT a JpaRepository: the ledger is append only, so this interface offers save and
 * reads but no update or delete method at all.
 */
public interface LedgerEntryRepository extends Repository<LedgerEntry, UUID> {

    LedgerEntry save(LedgerEntry entry);

    boolean existsByWalletIdAndReferenceTypeAndReferenceIdAndBucket(
            UUID walletId, LedgerReferenceType type, UUID referenceId, LedgerBucket bucket);

    Optional<LedgerEntry> findByWalletIdAndReferenceTypeAndReferenceIdAndBucket(
            UUID walletId, LedgerReferenceType type, UUID referenceId, LedgerBucket bucket);

    Page<LedgerEntry> findByWalletId(UUID walletId, Pageable pageable);

    List<LedgerEntry> findByReferenceIdOrderByCreatedAtAscIdAsc(UUID referenceId);

    long countByWalletId(UUID walletId);

    /** Sum of one bucket and direction of a wallet; null when there are no rows. */
    @Query(
            "select sum(e.amount) from LedgerEntry e "
                    + "where e.walletId = :walletId and e.bucket = :bucket "
                    + "and e.direction = :direction")
    BigDecimal sumAmount(
            @Param("walletId") UUID walletId,
            @Param("bucket") LedgerBucket bucket,
            @Param("direction") LedgerDirection direction);

    /** Total of payment holds taken since {@code since}; null when there are none. */
    @Query(
            "select sum(h.amount) from LedgerEntry h "
                    + "where h.walletId = :walletId and h.bucket = :bucket "
                    + "and h.referenceType = :holdType and h.createdAt >= :since")
    BigDecimal sumHoldsSince(
            @Param("walletId") UUID walletId,
            @Param("bucket") LedgerBucket bucket,
            @Param("holdType") LedgerReferenceType holdType,
            @Param("since") Instant since);

    /** Total released from exactly those holds taken since {@code since}; null when none. */
    @Query(
            "select sum(r.amount) from LedgerEntry r "
                    + "where r.walletId = :walletId and r.bucket = :bucket "
                    + "and r.referenceType = :releaseType "
                    + "and r.referenceId in (select h.referenceId from LedgerEntry h "
                    + "where h.walletId = :walletId and h.bucket = :bucket "
                    + "and h.referenceType = :holdType and h.createdAt >= :since)")
    BigDecimal sumReleasesOfHoldsSince(
            @Param("walletId") UUID walletId,
            @Param("bucket") LedgerBucket bucket,
            @Param("holdType") LedgerReferenceType holdType,
            @Param("releaseType") LedgerReferenceType releaseType,
            @Param("since") Instant since);
}
