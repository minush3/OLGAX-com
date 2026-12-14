package com.olgax.hr.model;

public enum PayrollStatus {
    DRAFT,
    APPROVED,
    PAID,
    // Retained so pre-existing rows remain readable.
    COMPLETED,
    CANCELLED
}
