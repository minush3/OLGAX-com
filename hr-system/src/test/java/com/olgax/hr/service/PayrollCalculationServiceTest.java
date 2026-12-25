package com.olgax.hr.service;

import com.olgax.hr.dto.PayrollCalculationResult;
import com.olgax.hr.exception.PayrollProcessingException;
import com.olgax.hr.model.Deduction;
import com.olgax.hr.model.DeductionType;
import com.olgax.hr.model.Employee;
import com.olgax.hr.model.SalaryStructure;
import com.olgax.hr.model.UnpaidLeaveDeductionStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PayrollCalculationServiceTest {

    private PayrollCalculationService calculationService;

    @BeforeEach
    void setUp() {
        calculationService = new PayrollCalculationService();
    }

    @Test
    void testCalculateNetPay_DirectInputs() {
        BigDecimal basicSalary = new BigDecimal("5000.00");
        BigDecimal allowances = new BigDecimal("1200.00");
        BigDecimal deductions = new BigDecimal("300.00");
        BigDecimal tax = new BigDecimal("450.00");

        PayrollCalculationResult result = calculationService.calculateNetPay(basicSalary, allowances, deductions, tax);

        assertNotNull(result);
        assertEquals(new BigDecimal("5000.00"), result.getBasicSalary());
        assertEquals(new BigDecimal("1200.00"), result.getAllowances());
        assertEquals(new BigDecimal("6200.00"), result.getGrossPay()); // 5000 + 1200
        assertEquals(new BigDecimal("450.00"), result.getTaxAmount());
        assertEquals(new BigDecimal("300.00"), result.getDeductionsAmount());
        assertEquals(new BigDecimal("750.00"), result.getTotalDeductions()); // 450 + 300
        assertEquals(new BigDecimal("5450.00"), result.getNetPay()); // 6200 - 750
    }

    @Test
    void testCalculateNetPay_WithNulls_DefaultsToZero() {
        PayrollCalculationResult result = calculationService.calculateNetPay(
                new BigDecimal("3000.00"), null, null, null);

        assertNotNull(result);
        assertEquals(new BigDecimal("3000.00"), result.getBasicSalary());
        assertEquals(new BigDecimal("0.00"), result.getAllowances());
        assertEquals(new BigDecimal("3000.00"), result.getGrossPay());
        assertEquals(new BigDecimal("0.00"), result.getTotalDeductions());
        assertEquals(new BigDecimal("3000.00"), result.getNetPay());
        assertEquals(UnpaidLeaveDeductionStatus.PENDING, result.getUnpaidLeaveDeductionStatus());
        assertNull(result.getUnpaidLeaveDeductionAmount());
    }

    @Test
    void calculateNetPayIncludesOnlyAnExplicitlyProvidedUnpaidLeaveAmount() {
        PayrollCalculationResult result = calculationService.calculateNetPay(
                new BigDecimal("5000.00"),
                new BigDecimal("500.00"),
                new BigDecimal("100.00"),
                new BigDecimal("200.00"),
                new BigDecimal("300.00"));

        assertEquals(UnpaidLeaveDeductionStatus.APPLIED, result.getUnpaidLeaveDeductionStatus());
        assertEquals(new BigDecimal("300.00"), result.getUnpaidLeaveDeductionAmount());
        assertEquals(new BigDecimal("100.00"), result.getDeductionsAmount());
        assertEquals(new BigDecimal("600.00"), result.getTotalDeductions());
        assertEquals(new BigDecimal("4900.00"), result.getNetPay());
    }

    @Test
    void calculateNetPayRejectsUnroundedUnpaidLeaveAmount() {
        assertThrows(PayrollProcessingException.class, () -> calculationService.calculateNetPay(
                new BigDecimal("5000.00"),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                new BigDecimal("1.234")));
    }

    @Test
    void testCalculateNetPay_NegativeSalary_ThrowsException() {
        assertThrows(PayrollProcessingException.class, () ->
                calculationService.calculateNetPay(new BigDecimal("-100.00"), BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO)
        );
    }

    @Test
    void testCalculateForSalaryStructure_WithAttachedDeductions() {
        Employee employee = new Employee();
        employee.setId(1L);
        employee.setFirstName("John");
        employee.setLastName("Doe");

        List<Deduction> deductions = new ArrayList<>();
        // Fixed deduction
        deductions.add(Deduction.builder()
                .name("Health Insurance")
                .type(DeductionType.FIXED)
                .amount(new BigDecimal("150.00"))
                .build());

        // Percentage deduction (5% of basic salary 4000 = 200)
        deductions.add(Deduction.builder()
                .name("Provident Fund")
                .type(DeductionType.PERCENTAGE)
                .percentage(new BigDecimal("5.00"))
                .build());

        // Explicit Tax deduction
        deductions.add(Deduction.builder()
                .name("Income Tax")
                .type(DeductionType.FIXED)
                .amount(new BigDecimal("300.00"))
                .tax(true)
                .build());

        SalaryStructure structure = SalaryStructure.builder()
                .employee(employee)
                .basicSalary(new BigDecimal("4000.00"))
                .housingAllowance(new BigDecimal("500.00"))
                .transportAllowance(new BigDecimal("200.00"))
                .otherAllowances(new BigDecimal("100.00"))
                .effectiveDate(LocalDate.now())
                .deductions(deductions)
                .build();

        PayrollCalculationResult result = calculationService.calculateForSalaryStructure(structure);

        // Allowances: 500 + 200 + 100 = 800
        // Gross Pay: 4000 + 800 = 4800
        // Non-tax deductions: 150 (Insurance) + 200 (5% of 4000 PF) = 350
        // Tax: 300
        // Total Deductions: 350 + 300 = 650
        // Net Pay: 4800 - 650 = 4150
        assertEquals(new BigDecimal("4000.00"), result.getBasicSalary());
        assertEquals(new BigDecimal("800.00"), result.getAllowances());
        assertEquals(new BigDecimal("4800.00"), result.getGrossPay());
        assertEquals(new BigDecimal("300.00"), result.getTaxAmount());
        assertEquals(new BigDecimal("350.00"), result.getDeductionsAmount());
        assertEquals(new BigDecimal("650.00"), result.getTotalDeductions());
        assertEquals(new BigDecimal("4150.00"), result.getNetPay());
    }

    @Test
    void calculateForSalaryStructureDoesNotInventTax() {
        SalaryStructure structure = SalaryStructure.builder()
                .basicSalary(new BigDecimal("4000.00"))
                .housingAllowance(new BigDecimal("300.00"))
                .transportAllowance(BigDecimal.ZERO)
                .otherAllowances(BigDecimal.ZERO)
                .deductions(new ArrayList<>())
                .build();

        PayrollCalculationResult result = calculationService.calculateForSalaryStructure(structure);

        assertEquals(new BigDecimal("0.00"), result.getTaxAmount());
        assertEquals(new BigDecimal("4300.00"), result.getNetPay());
    }

    @Test
    void calculateForSalaryStructureUsesExplicitTaxFlagNotDeductionName() {
        Deduction deduction = Deduction.builder()
                .name("Income Tax Relief")
                .type(DeductionType.FIXED)
                .amount(new BigDecimal("100.00"))
                .tax(false)
                .build();
        SalaryStructure structure = SalaryStructure.builder()
                .basicSalary(new BigDecimal("1000.00"))
                .deductions(List.of(deduction))
                .build();

        PayrollCalculationResult result = calculationService.calculateForSalaryStructure(structure);

        assertEquals(BigDecimal.ZERO.setScale(2), result.getTaxAmount());
        assertEquals(new BigDecimal("100.00"), result.getDeductionsAmount());
    }

    @Test
    void calculateForSalaryStructureRejectsZeroBasicSalary() {
        SalaryStructure structure = SalaryStructure.builder()
                .basicSalary(BigDecimal.ZERO)
                .housingAllowance(BigDecimal.ZERO)
                .transportAllowance(BigDecimal.ZERO)
                .otherAllowances(BigDecimal.ZERO)
                .deductions(new ArrayList<>())
                .build();

        assertThrows(PayrollProcessingException.class,
                () -> calculationService.calculateForSalaryStructure(structure));
    }

    @Test
    void calculateForSalaryStructureRejectsPercentageAboveOneHundred() {
        Deduction invalidDeduction = Deduction.builder()
                .name("Invalid")
                .type(DeductionType.PERCENTAGE)
                .percentage(new BigDecimal("100.01"))
                .build();
        SalaryStructure structure = SalaryStructure.builder()
                .basicSalary(new BigDecimal("1000.00"))
                .deductions(List.of(invalidDeduction))
                .build();

        assertThrows(PayrollProcessingException.class,
                () -> calculationService.calculateForSalaryStructure(structure));
    }

    @Test
    void calculateNetPayRejectsNegativeNetPay() {
        assertThrows(PayrollProcessingException.class, () ->
                calculationService.calculateNetPay(
                        new BigDecimal("100.00"),
                        BigDecimal.ZERO,
                        new BigDecimal("80.00"),
                        new BigDecimal("50.00")));
    }

    @Test
    void calculateForSalaryStructureRejectsMissingBasicSalary() {
        SalaryStructure structure = SalaryStructure.builder()
                .housingAllowance(BigDecimal.ZERO)
                .transportAllowance(BigDecimal.ZERO)
                .otherAllowances(BigDecimal.ZERO)
                .deductions(new ArrayList<>())
                .build();

        assertThrows(PayrollProcessingException.class,
                () -> calculationService.calculateForSalaryStructure(structure));
    }

    @Test
    void calculateForSalaryStructureAllowsZeroAndOneHundredPercentageDeductionBoundaries() {
        Deduction zeroDeduction = Deduction.builder()
                .name("Zero")
                .type(DeductionType.PERCENTAGE)
                .percentage(BigDecimal.ZERO)
                .build();
        Deduction maximumDeduction = Deduction.builder()
                .name("Maximum")
                .type(DeductionType.PERCENTAGE)
                .percentage(new BigDecimal("100.00"))
                .build();
        SalaryStructure structure = SalaryStructure.builder()
                .basicSalary(new BigDecimal("1000.00"))
                .deductions(List.of(zeroDeduction, maximumDeduction))
                .build();

        PayrollCalculationResult result = calculationService.calculateForSalaryStructure(structure);

        assertEquals(new BigDecimal("1000.00"), result.getDeductionsAmount());
        assertEquals(BigDecimal.ZERO.setScale(2), result.getNetPay());
    }

    @Test
    void calculateForSalaryStructureRejectsNegativeFixedDeduction() {
        Deduction negativeDeduction = Deduction.builder()
                .name("Negative")
                .type(DeductionType.FIXED)
                .amount(new BigDecimal("-1.00"))
                .build();
        SalaryStructure structure = SalaryStructure.builder()
                .basicSalary(new BigDecimal("1000.00"))
                .deductions(List.of(negativeDeduction))
                .build();

        assertThrows(PayrollProcessingException.class,
                () -> calculationService.calculateForSalaryStructure(structure));
    }

    @Test
    void calculateForSalaryStructureRejectsNegativeAllowance() {
        SalaryStructure structure = SalaryStructure.builder()
                .basicSalary(new BigDecimal("1000.00"))
                .housingAllowance(new BigDecimal("-1.00"))
                .deductions(new ArrayList<>())
                .build();

        assertThrows(PayrollProcessingException.class,
                () -> calculationService.calculateForSalaryStructure(structure));
    }

    @Test
    void payrollAmountsUseHalfUpTwoDecimalRounding() {
        PayrollCalculationResult result = calculationService.calculateNetPay(
                new BigDecimal("1000.005"),
                new BigDecimal("0.005"),
                new BigDecimal("100.004"),
                new BigDecimal("50.004"));

        assertEquals(new BigDecimal("1000.01"), result.getBasicSalary());
        assertEquals(new BigDecimal("0.01"), result.getAllowances());
        assertEquals(new BigDecimal("100.00"), result.getDeductionsAmount());
        assertEquals(new BigDecimal("50.00"), result.getTaxAmount());
        assertEquals(new BigDecimal("1000.02"), result.getGrossPay());
        assertEquals(new BigDecimal("850.02"), result.getNetPay());
    }
}
