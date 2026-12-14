package com.paylink.catalog.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "biller_services")
@Getter
@Setter
public class BillerServiceEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "biller_id", nullable = false)
    private Biller biller;

    @Column(unique = true, nullable = false, length = 60)
    private String serviceCode;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false)
    private boolean supportsLiveInquiry = true;

    @Column(nullable = false)
    private boolean active = true;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal minAmount = new BigDecimal("5.0000");

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal maxAmount = new BigDecimal("10000.0000");

    @Column(columnDefinition = "TEXT", nullable = false)
    private String inputSchemaJson; // Serialized List<InputFieldDto>

    @Column(nullable = false)
    private Instant updatedAt;
}
