package com.paylink.catalog.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "billers")
@Getter
@Setter
public class Biller {

    @Id
    private UUID id;

    @Column(unique = true, nullable = false, length = 50)
    private String code;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 40)
    private String category; // ELECTRICITY, WATER, MOBILE, INTERNET

    @Column(nullable = false)
    private boolean active = true;

    @OneToMany(mappedBy = "biller", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<BillerServiceEntity> services = new ArrayList<>();

    @Column(nullable = false)
    private Instant updatedAt;
}
