package com.olgax.hr.integration.leave;

import com.olgax.hr.model.Employee;
import com.olgax.hr.model.PayrollRun;
import com.olgax.hr.model.SalaryStructure;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.beans.factory.ObjectProvider;

import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class UnpaidLeaveDeductionServiceTest {
    @Mock
    private ObjectProvider<ApprovedUnpaidLeaveProvider> leaveProvider;

    @Mock
    private ObjectProvider<UnpaidLeaveDeductionPolicy> deductionPolicy;

    private UnpaidLeaveDeductionService service;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        service = new UnpaidLeaveDeductionService(leaveProvider, deductionPolicy);
    }

    @Test
    void failsExplicitlyWhileLeaveContractIsPending() {
        when(leaveProvider.getIfAvailable()).thenReturn(null);

        UnpaidLeaveProviderException exception = assertThrows(
                UnpaidLeaveProviderException.class,
                () -> service.calculate(employee(), payrollRun(), salaryStructure()));

        assertEquals(UnpaidLeaveProviderException.Category.PENDING_API_CONTRACT, exception.getCategory());
    }

    @Test
    void rejectsDuplicateLeaveReferencesInsteadOfApplyingThemTwice() {
        ApprovedUnpaidLeaveProvider provider = mock(ApprovedUnpaidLeaveProvider.class);
        UnpaidLeaveDeductionPolicy policy = mock(UnpaidLeaveDeductionPolicy.class);
        ApprovedUnpaidLeavePeriod period = new ApprovedUnpaidLeavePeriod(
                "leave-reference-1", LocalDate.of(2026, 10, 5), LocalDate.of(2026, 10, 6), null, null);
        when(leaveProvider.getIfAvailable()).thenReturn(provider);
        when(deductionPolicy.getIfAvailable()).thenReturn(policy);
        when(provider.findApprovedUnpaidLeave(7L, payrollRun().getStartDate(), payrollRun().getEndDate()))
                .thenReturn(List.of(period, period));

        UnpaidLeaveProviderException exception = assertThrows(
                UnpaidLeaveProviderException.class,
                () -> service.calculate(employee(), payrollRun(), salaryStructure()));

        assertEquals(UnpaidLeaveProviderException.Category.INVALID_RESPONSE, exception.getCategory());
        verifyNoInteractions(policy);
    }

    @Test
    void propagatesUnavailableLeaveApiInsteadOfReturningZero() {
        ApprovedUnpaidLeaveProvider provider = mock(ApprovedUnpaidLeaveProvider.class);
        UnpaidLeaveDeductionPolicy policy = mock(UnpaidLeaveDeductionPolicy.class);
        when(leaveProvider.getIfAvailable()).thenReturn(provider);
        when(deductionPolicy.getIfAvailable()).thenReturn(policy);
        when(provider.findApprovedUnpaidLeave(7L, payrollRun().getStartDate(), payrollRun().getEndDate()))
                .thenThrow(new UnpaidLeaveProviderException(
                        UnpaidLeaveProviderException.Category.UNAVAILABLE,
                        "Leave API unavailable."));

        UnpaidLeaveProviderException exception = assertThrows(
                UnpaidLeaveProviderException.class,
                () -> service.calculate(employee(), payrollRun(), salaryStructure()));

        assertEquals(UnpaidLeaveProviderException.Category.UNAVAILABLE, exception.getCategory());
        verifyNoInteractions(policy);
    }

    @Test
    void returnsTheConfiguredPolicyAmountWithoutDerivingADailyRate() {
        ApprovedUnpaidLeaveProvider provider = mock(ApprovedUnpaidLeaveProvider.class);
        UnpaidLeaveDeductionPolicy policy = mock(UnpaidLeaveDeductionPolicy.class);
        ApprovedUnpaidLeavePeriod period = new ApprovedUnpaidLeavePeriod(
                "leave-reference-2", LocalDate.of(2026, 10, 5), LocalDate.of(2026, 10, 6), null, null);
        PayrollRun run = payrollRun();
        SalaryStructure salary = salaryStructure();
        when(leaveProvider.getIfAvailable()).thenReturn(provider);
        when(deductionPolicy.getIfAvailable()).thenReturn(policy);
        when(provider.findApprovedUnpaidLeave(7L, run.getStartDate(), run.getEndDate()))
                .thenReturn(List.of(period));
        when(policy.calculate(anyList(), any(SalaryStructure.class), eq(run.getStartDate()), eq(run.getEndDate())))
                .thenReturn(new BigDecimal("125.00"));

        UnpaidLeaveDeduction deduction = service.calculate(employee(), run, salary);

        assertEquals(new BigDecimal("125.00"), deduction.amount());
        assertEquals(List.of("leave-reference-2"), deduction.sourceReferences());
    }

    private Employee employee() {
        Employee employee = new Employee();
        employee.setId(7L);
        return employee;
    }

    private PayrollRun payrollRun() {
        return PayrollRun.builder()
                .startDate(LocalDate.of(2026, 10, 1))
                .endDate(LocalDate.of(2026, 10, 31))
                .build();
    }

    private SalaryStructure salaryStructure() {
        return SalaryStructure.builder().basicSalary(new java.math.BigDecimal("1000.00")).build();
    }
}
