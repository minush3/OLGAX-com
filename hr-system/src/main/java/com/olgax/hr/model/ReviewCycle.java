package com.olgax.hr.model;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDate;

@Entity
@Table(name = "review_cycles")
@Data
public class ReviewCycle {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name; // e.g., "2026 Annual Review"

    private LocalDate startDate;

    private LocalDate endDate;

    private String status = "DRAFT"; // DRAFT, ACTIVE, CLOSED
}
