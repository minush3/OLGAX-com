package com.olgax.hr.model;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDate;

@Entity
@Table(name = "appraisals")
@Data
public class Appraisal {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @ManyToOne
    @JoinColumn(name = "review_cycle_id", nullable = false)
    private ReviewCycle reviewCycle;

    @Column(length = 1000)
    private String selfReview;

    @Column(length = 1000)
    private String managerReview;

    private Integer rating; // 1 to 5

    private String status = "SELF_REVIEW_PENDING"; // SELF_REVIEW_PENDING, MANAGER_REVIEW_PENDING, FINALIZED

    private LocalDate updatedAt = LocalDate.now();
}
