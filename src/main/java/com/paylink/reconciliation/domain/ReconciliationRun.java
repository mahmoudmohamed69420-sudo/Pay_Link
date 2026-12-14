package com.paylink.reconciliation.domain;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "reconciliation_runs")
public class ReconciliationRun {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private LocalDate runDate = LocalDate.now();
    private String status;
}
