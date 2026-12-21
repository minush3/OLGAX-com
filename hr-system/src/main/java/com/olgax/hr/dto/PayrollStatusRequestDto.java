package com.olgax.hr.dto;

import com.olgax.hr.model.PayrollStatus;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PayrollStatusRequestDto {
    @NotNull(message = "Payroll status is required")
    private PayrollStatus status;
}
