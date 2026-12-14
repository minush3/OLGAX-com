package com.olgax.hr.integration.leave;

import com.olgax.hr.model.Employee;
import com.olgax.hr.model.PayrollRun;
import com.olgax.hr.model.SalaryStructure;
import com.olgax.hr.model.UnpaidLeaveDeductionStatus;
import com.olgax.hr.service.PayrollCalculationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class UnpaidLeaveIntegrationPendingTest {
    @Autowired
    private UnpaidLeaveDeductionService unpaidLeaveDeductionService;

    @Autowired
    private PayrollCalculationService payrollCalculationService;

    @Test
    void payrollRemainsAvailableWhileLeaveDeductionIsExplicitlyPending() {
        Employee employee = new Employee();
        employee.setId(7L);
        PayrollRun run = PayrollRun.builder()
                .startDate(LocalDate.of(2026, 10, 1))
                .endDate(LocalDate.of(2026, 10, 31))
                .build();
        SalaryStructure salary = SalaryStructure.builder()
                .basicSalary(new BigDecimal("1000.00"))
                .housingAllowance(BigDecimal.ZERO)
                .transportAllowance(BigDecimal.ZERO)
                .otherAllowances(BigDecimal.ZERO)
                .build();

        UnpaidLeaveProviderException pending = assertThrows(
                UnpaidLeaveProviderException.class,
                () -> unpaidLeaveDeductionService.calculate(employee, run, salary));
        var currentPayrollCalculation = payrollCalculationService.calculateForSalaryStructure(salary);

        assertEquals(UnpaidLeaveProviderException.Category.PENDING_API_CONTRACT, pending.getCategory());
        assertEquals(UnpaidLeaveDeductionStatus.PENDING, currentPayrollCalculation.getUnpaidLeaveDeductionStatus());
        assertNull(currentPayrollCalculation.getUnpaidLeaveDeductionAmount());
        assertEquals(new BigDecimal("1000.00"), currentPayrollCalculation.getNetPay());
    }
}
