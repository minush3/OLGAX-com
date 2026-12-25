package com.olgax.hr.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Check;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "contractor_payments")
@Check(constraints = "amount >= 0")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ContractorPayment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String contractorName;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private LocalDate paymentDate;

    @Column(nullable = false, length = 10)
    @Builder.Default
    private String currency = PayrollConstants.DEFAULT_CURRENCY;

    @Column(length = 1000)
    private String description;

    @Column(length = 100)
    private String invoiceReference;

    @Column(length = 100)
    private String contractorReference;

    @Column(length = 150)
    private String externalInvoiceReference;

    @Column(nullable = false, updatable = false, columnDefinition = "timestamp with time zone default current_timestamp")
    private Instant createdAt;

    private Instant lastSynchronizedAt;

    @Column(length = 1000)
    private String lastSyncError;

    @Column(length = 20)
    private String invoiceSyncMode;

    @Column(unique = true, length = 36)
    private String synchronizationKey;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    @Builder.Default
    private ContractorPaymentStatus paymentStatus = ContractorPaymentStatus.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    @Builder.Default
    private InvoiceSyncStatus invoiceSyncStatus = InvoiceSyncStatus.NOT_SYNCED;

    @PrePersist
    void initializeIntegrationFields() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (synchronizationKey == null) {
            synchronizationKey = UUID.randomUUID().toString();
        }
    }
}
