package com.olgax.hr.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import com.olgax.hr.model.ContractorPaymentStatus;
import com.olgax.hr.model.PayrollConstants;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class ContractorPaymentRequestDto {

    @NotBlank(message = "Contractor name is required")
    @Size(max = 150, message = "Contractor name must not exceed 150 characters")
    private String contractorName;

    @NotNull(message = "Payment amount is required")
    @DecimalMin(value = "0.0", message = "Payment amount cannot be negative")
    @Digits(integer = 12, fraction = 2, message = "Payment amount supports up to 12 digits and 2 decimals")
    private BigDecimal amount;

    @NotNull(message = "Payment date is required")
    private LocalDate paymentDate;

    @Size(max = 10, message = "Currency code must not exceed 10 characters")
    @Pattern(regexp = "[A-Z]{3}", message = "Currency must be a three-letter uppercase code")
    private String currency = PayrollConstants.DEFAULT_CURRENCY;

    @Size(max = 1000, message = "Description must not exceed 1000 characters")
    private String description;

    @Size(max = 100, message = "Invoice reference must not exceed 100 characters")
    private String invoiceReference;

    @Size(max = 100, message = "Contractor reference must not exceed 100 characters")
    private String contractorReference;

    private ContractorPaymentStatus paymentStatus = ContractorPaymentStatus.PENDING;
}
