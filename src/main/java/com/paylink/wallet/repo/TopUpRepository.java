package com.paylink.wallet.repo;

import com.paylink.wallet.domain.TopUp;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TopUpRepository extends JpaRepository<TopUp, UUID> {}
