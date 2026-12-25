package com.olgax.hr.service;

import com.olgax.hr.dto.PayrollCalculationResult;
import com.olgax.hr.exception.PayrollProcessingException;
import com.olgax.hr.model.Deduction;
import com.olgax.hr.model.DeductionType;
import com.olgax.hr.model.SalaryStructure;
import com.olgax.hr.model.UnpaidLeaveDeductionStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * PayrollCalculationService (v0.1)
 *
 * Provides core payroll calculation logic:
 * - Gross Pay = Basic Salary + Allowances (Housing + Transport + Other)
 * - Deductions = Sum of fixed and percentage-based employee deductions
 * - Tax = deductions explicitly marked as tax
 * - Net Pay = Gross Pay - (Tax + Deductions)
 */
@Service
public class PayrollCalculationService {

    public static final RoundingMode ROUNDING_MODE = RoundingMode.HALF_UP;
    public static final int SCALE = 2;

    /**
     * Core calculation taking basic salary, allowances, deductions, and tax.
     *
     * @param basicSalary     employee base salary
     * @param allowances      total allowances (housing, transport, other)
     * @param otherDeductions non-tax deductions (insurance, pension, loan, etc.)
     * @param taxAmount       tax withholding amount
     * @return PayrollCalculationResult containing the breakdown and net pay
     */
    public PayrollCalculationResult calculateNetPay(
            BigDecimal basicSalary,
            BigDecimal allowances,
            BigDecimal otherDeductions,
            BigDecimal taxAmount) {
        return calculateNetPay(basicSalary, allowances, otherDeductions, taxAmount, null);
    }

    public PayrollCalculationResult calculateNetPay(
            BigDecimal basicSalary,
            BigDecimal allowances,
            BigDecimal otherDeductions,
            BigDecimal taxAmount,
            BigDecimal unpaidLeaveDeduction) {

        BigDecimal safeBasic = basicSalary != null 
                ? basicSalary.setScale(SCALE, ROUNDING_MODE) 
                : BigDecimal.ZERO.setScale(SCALE, ROUNDING_MODE);

        BigDecimal safeAllowances = allowances != null 
                ? allowances.setScale(SCALE, ROUNDING_MODE) 
                : BigDecimal.ZERO.setScale(SCALE, ROUNDING_MODE);

        BigDecimal safeDeductions = otherDeductions != null 
                ? otherDeductions.setScale(SCALE, ROUNDING_MODE) 
                : BigDecimal.ZERO.setScale(SCALE, ROUNDING_MODE);

        BigDecimal safeTax = taxAmount != null 
                ? taxAmount.setScale(SCALE, ROUNDING_MODE) 
                : BigDecimal.ZERO.setScale(SCALE, ROUNDING_MODE);
        BigDecimal safeUnpaidLeaveDeduction = unpaidLeaveDeduction != null
                ? scaleConfirmedUnpaidLeaveDeduction(unpaidLeaveDeduction)
                : BigDecimal.ZERO.setScale(SCALE, ROUNDING_MODE);

        if (safeBasic.compareTo(BigDecimal.ZERO) < 0) {
            throw new PayrollProcessingException("Basic salary cannot be negative: " + safeBasic);
        }

        if (safeAllowances.compareTo(BigDecimal.ZERO) < 0) {
            throw new PayrollProcessingException("Allowances cannot be negative: " + safeAllowances);
        }

        if (safeDeductions.compareTo(BigDecimal.ZERO) < 0) {
            throw new PayrollProcessingException("Deductions cannot be negative: " + safeDeductions);
        }

        if (safeTax.compareTo(BigDecimal.ZERO) < 0) {
            throw new PayrollProcessingException("Tax cannot be negative: " + safeTax);
        }

        if (safeUnpaidLeaveDeduction.compareTo(BigDecimal.ZERO) < 0) {
            throw new PayrollProcessingException("Unpaid-leave deduction cannot be negative");
        }

        // 1. Gross Pay = Basic Salary + Allowances
        BigDecimal grossPay = safeBasic.add(safeAllowances).setScale(SCALE, ROUNDING_MODE);

        // 2. Total Deductions = Tax + Other Deductions
        BigDecimal totalDeductions = safeTax.add(safeDeductions)
                .add(safeUnpaidLeaveDeduction)
                .setScale(SCALE, ROUNDING_MODE);

        // 3. Net Pay = Gross Pay - Total Deductions
        BigDecimal netPay = grossPay.subtract(totalDeductions).setScale(SCALE, ROUNDING_MODE);
        if (netPay.compareTo(BigDecimal.ZERO) < 0) {
            throw new PayrollProcessingException(
                    "Net pay cannot be negative; deductions exceed gross pay");
        }

        return PayrollCalculationResult.builder()
                .basicSalary(safeBasic)
                .allowances(safeAllowances)
                .grossPay(grossPay)
                .taxAmount(safeTax)
                .deductionsAmount(safeDeductions)
                .unpaidLeaveDeductionAmount(unpaidLeaveDeduction == null ? null : safeUnpaidLeaveDeduction)
                .unpaidLeaveDeductionStatus(unpaidLeaveDeduction == null
                        ? UnpaidLeaveDeductionStatus.PENDING : UnpaidLeaveDeductionStatus.APPLIED)
                .totalDeductions(totalDeductions)
                .netPay(netPay)
                .build();
    }

    /**
     * Calculates payroll breakdown directly from an employee's SalaryStructure entity.
     * Evaluates all attached deductions (both fixed amount and percentage of base).
     *
     * @param structure the employee's active salary structure
     * @return PayrollCalculationResult
     */
    public PayrollCalculationResult calculateForSalaryStructure(SalaryStructure structure) {
        return calculateForSalaryStructure(structure, null);
    }

    public PayrollCalculationResult calculateForSalaryStructure(
            SalaryStructure structure,
            BigDecimal unpaidLeaveDeduction) {
        if (structure == null) {
            throw new PayrollProcessingException("Salary structure cannot be null");
        }

        if (structure.getBasicSalary() == null) {
            throw new PayrollProcessingException("Basic salary is required");
        }
        BigDecimal basicSalary = structure.getBasicSalary().setScale(SCALE, ROUNDING_MODE);
        if (basicSalary.compareTo(BigDecimal.ZERO) <= 0) {
            throw new PayrollProcessingException("Basic salary must be greater than zero");
        }

        validateNonNegative(valueOrZero(structure.getHousingAllowance()), "Housing allowance");
        validateNonNegative(valueOrZero(structure.getTransportAllowance()), "Transport allowance");
        validateNonNegative(valueOrZero(structure.getOtherAllowances()), "Other allowances");
        BigDecimal allowances = structure.getTotalAllowances().setScale(SCALE, ROUNDING_MODE);
        validateNonNegative(allowances, "Allowances");

        BigDecimal computedDeductions = BigDecimal.ZERO;
        BigDecimal computedTax = BigDecimal.ZERO;

        List<Deduction> deductions = structure.getDeductions();
        if (deductions != null && !deductions.isEmpty()) {
            for (Deduction deduction : deductions) {
                if (deduction == null) {
                    throw new PayrollProcessingException("Deduction cannot be null");
                }
                if (deduction.getType() == null) {
                    throw new PayrollProcessingException("Deduction type is required");
                }
                BigDecimal deductionValue;
                if (deduction.getType() == DeductionType.PERCENTAGE) {
                    if (deduction.getPercentage() == null
                            || deduction.getPercentage().compareTo(BigDecimal.ZERO) < 0
                            || deduction.getPercentage().compareTo(BigDecimal.valueOf(100)) > 0) {
                        throw new PayrollProcessingException("Deduction percentage must be between 0 and 100");
                    }
                    deductionValue = basicSalary.multiply(deduction.getPercentage())
                            .divide(BigDecimal.valueOf(100), SCALE, ROUNDING_MODE);
                } else {
                    if (deduction.getAmount() == null) {
                        throw new PayrollProcessingException("Fixed deduction amount is required");
                    }
                    deductionValue = deduction.getAmount().setScale(SCALE, ROUNDING_MODE);
                }
                validateNonNegative(deductionValue, "Deduction");

                if (deduction.isTax()) {
                    computedTax = computedTax.add(deductionValue);
                } else {
                    computedDeductions = computedDeductions.add(deductionValue);
                }
            }
        }

        return calculateNetPay(basicSalary, allowances, computedDeductions, computedTax, unpaidLeaveDeduction);
    }

    private void validateNonNegative(BigDecimal amount, String fieldName) {
        if (amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new PayrollProcessingException(fieldName + " cannot be negative");
        }
    }

    private BigDecimal scaleConfirmedUnpaidLeaveDeduction(BigDecimal amount) {
        BigDecimal normalized = amount.stripTrailingZeros();
        if (normalized.scale() > SCALE) {
            throw new PayrollProcessingException(
                    "Unpaid-leave deduction must be rounded by the approved policy before payroll calculation");
        }
        return amount.setScale(SCALE, RoundingMode.UNNECESSARY);
    }

    private BigDecimal valueOrZero(BigDecimal amount) {
        return amount == null ? BigDecimal.ZERO : amount;
    }
}
