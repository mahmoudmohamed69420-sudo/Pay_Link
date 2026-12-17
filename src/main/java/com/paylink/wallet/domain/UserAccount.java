package com.paylink.wallet.domain;

import com.paylink.shared.contract.AccountStatus;
import com.paylink.shared.contract.UserRole;
import com.paylink.shared.contract.VerificationLevel;
import com.paylink.shared.error.ConflictException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** A person or agent who can sign in: identity, verification tier and block state. */
@Entity
@Table(name = "users")
public class UserAccount {

    @Id
    @Column(name = "user_id")
    private UUID id;

    @Column(name = "phone_number", nullable = false)
    private String phoneNumber;

    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UserRole role;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_level", nullable = false)
    private VerificationLevel verificationLevel;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_status", nullable = false)
    private AccountStatus accountStatus;

    @Column(name = "blocked_until")
    private Instant blockedUntil;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected UserAccount() {}

    /** A new active account at the BASIC verification level. */
    public static UserAccount register(
            String phoneNumber, String email, String passwordHash, UserRole role, Instant now) {
        UserAccount user = new UserAccount();
        user.id = UUID.randomUUID();
        user.phoneNumber = phoneNumber;
        user.email = email;
        user.passwordHash = passwordHash;
        user.role = role;
        user.verificationLevel = VerificationLevel.BASIC;
        user.accountStatus = AccountStatus.ACTIVE;
        user.createdAt = now;
        return user;
    }

    /** A temporary block stops counting once its end has passed. */
    public boolean isBlockedAt(Instant at) {
        return accountStatus == AccountStatus.BLOCKED
                && (blockedUntil == null || at.isBefore(blockedUntil));
    }

    /** Status as seen at {@code at}: an expired temporary block reads as ACTIVE. */
    public AccountStatus effectiveStatus(Instant at) {
        return isBlockedAt(at) ? AccountStatus.BLOCKED : AccountStatus.ACTIVE;
    }

    /** BASIC to VERIFIED (US-02). Only an active, not yet verified account can be upgraded. */
    public void upgradeToVerified(Instant now) {
        if (isBlockedAt(now)) {
            throw new ConflictException("ACCOUNT_BLOCKED", "A blocked account cannot be upgraded");
        }
        if (verificationLevel == VerificationLevel.VERIFIED) {
            throw new ConflictException("ALREADY_VERIFIED", "Account is already verified");
        }
        verificationLevel = VerificationLevel.VERIFIED;
    }

    /**
     * Block the account. {@code until} is null for a manual block. Only customers and agents can
     * be blocked, and an account that is already manually blocked cannot be blocked again.
     */
    public void block(Instant until, Instant now) {
        if (role != UserRole.CUSTOMER && role != UserRole.AGENT) {
            throw new ConflictException(
                    "ACCOUNT_NOT_BLOCKABLE", "Only customer and agent accounts can be blocked");
        }
        if (isBlockedAt(now) && blockedUntil == null) {
            throw new ConflictException("ACCOUNT_ALREADY_BLOCKED", "Account is already blocked");
        }
        accountStatus = AccountStatus.BLOCKED;
        blockedUntil = until;
    }

    public void unblock(Instant now) {
        if (!isBlockedAt(now)) {
            throw new ConflictException("ACCOUNT_NOT_BLOCKED", "Account is not blocked");
        }
        accountStatus = AccountStatus.ACTIVE;
        blockedUntil = null;
    }

    public UUID getId() {
        return id;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public UserRole getRole() {
        return role;
    }

    public VerificationLevel getVerificationLevel() {
        return verificationLevel;
    }

    public AccountStatus getAccountStatus() {
        return accountStatus;
    }

    public Instant getBlockedUntil() {
        return blockedUntil;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
