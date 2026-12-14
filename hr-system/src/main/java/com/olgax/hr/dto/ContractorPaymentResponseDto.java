package com.olgax.hr.dto;

import lombok.Builder;
import lombok.Value;
import com.olgax.hr.model.ContractorPaymentStatus;
import com.olgax.hr.model.InvoiceSyncStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

@Value
@Builder
public class ContractorPaymentResponseDto {
    Long id;
    String contractorName;
    BigDecimal amount;
    LocalDate paymentDate;
    String currency;
    String description;
    String invoiceReference;
    ContractorPaymentStatus paymentStatus;
    InvoiceSyncStatus invoiceSyncStatus;
}
