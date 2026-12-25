package com.olgax.hr.service;

import com.olgax.hr.dto.PayrollCalculationResult;
import com.olgax.hr.dto.PayrollRunRequestDto;
import com.olgax.hr.dto.PayrollRunResponseDto;
import com.olgax.hr.exception.PayrollProcessingException;
import com.olgax.hr.model.Employee;
import com.olgax.hr.model.PayrollRun;
import com.olgax.hr.model.PayrollStatus;
import com.olgax.hr.model.Payslip;
import com.olgax.hr.model.SalaryStructure;
import com.olgax.hr.model.UnpaidLeaveDeductionStatus;
import com.olgax.hr.repository.EmployeeRepository;
import com.olgax.hr.repository.PayrollRunRepository;
import com.olgax.hr.repository.PayslipRepository;
import com.olgax.hr.repository.SalaryStructureRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PayrollServiceTest {

    @Mock
    private PayrollRunRepository payrollRunRepository;

    @Mock
    private PayslipRepository payslipRepository;

    @Mock
    private SalaryStructureRepository salaryStructureRepository;

    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private PayrollCalculationService calculationService;

    @InjectMocks
    private PayrollService payrollService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void testTriggerPayrollRun_Success() {
        Employee employee = new Employee();
        employee.setId(10L);
        employee.setFirstName("Alice");
        employee.setLastName("Smith");
        employee.setEmail("alice@example.com");
        employee.setActive(true);

        SalaryStructure structure = SalaryStructure.builder()
                .id(1L)
                .employee(employee)
                .basicSalary(new BigDecimal("3000.00"))
                .housingAllowance(new BigDecimal("500.00"))
                .transportAllowance(new BigDecimal("200.00"))
                .currency("LKR")
                .effectiveDate(LocalDate.of(2026, 10, 1))
                .active(true)
                .build();

        PayrollCalculationResult calcResult = PayrollCalculationResult.builder()
                .basicSalary(new BigDecimal("3000.00"))
                .allowances(new BigDecimal("700.00"))
                .grossPay(new BigDecimal("3700.00"))
                .taxAmount(new BigDecimal("170.00"))
                .deductionsAmount(new BigDecimal("100.00"))
                .totalDeductions(new BigDecimal("270.00"))
                .netPay(new BigDecimal("3430.00"))
                .build();

        PayrollRunRequestDto request = PayrollRunRequestDto.builder()
                .period("2026-10")
                .startDate(LocalDate.of(2026, 10, 1))
                .endDate(LocalDate.of(2026, 10, 31))
                .paymentDate(LocalDate.of(2026, 10, 31))
                .build();

        when(payrollRunRepository.existsByPeriod("2026-10")).thenReturn(false);
        when(employeeRepository.findAll()).thenReturn(List.of(employee));
        when(salaryStructureRepository.findByEmployeeIdAndActiveTrue(10L)).thenReturn(Optional.of(structure));
        when(calculationService.calculateForSalaryStructure(structure)).thenReturn(calcResult);
        when(payrollRunRepository.save(any(PayrollRun.class))).thenAnswer(invocation -> {
            PayrollRun run = invocation.getArgument(0);
            run.setId(100L);
            return run;
        });

        PayrollRunResponseDto response = payrollService.triggerPayrollRun(request);

        assertNotNull(response);
        assertEquals("2026-10", response.getPeriod());
        assertEquals(PayrollStatus.DRAFT, response.getStatus());
        assertEquals(1, response.getTotalEmployees());
        assertEquals(new BigDecimal("3000.00"), response.getTotalBasicSalary());
        assertEquals(new BigDecimal("700.00"), response.getTotalAllowances());
        assertEquals(new BigDecimal("3700.00"), response.getTotalGrossPay());
        assertEquals(new BigDecimal("170.00"), response.getTotalTax());
        assertEquals(new BigDecimal("270.00"), response.getTotalDeductions());
        assertEquals(new BigDecimal("3430.00"), response.getTotalNetPay());
        assertEquals(1, response.getPayslips().size());
        assertEquals(UnpaidLeaveDeductionStatus.PENDING,
                response.getPayslips().get(0).getUnpaidLeaveDeductionStatus());
        assertNull(response.getPayslips().get(0).getUnpaidLeaveDeductionAmount());

        verify(payrollRunRepository, times(1)).save(any(PayrollRun.class));
    }

    @Test
    void calculationFailureDoesNotSavePayrollRun() {
        Employee employee = new Employee();
        employee.setId(9L);
        employee.setActive(true);
        SalaryStructure structure = SalaryStructure.builder()
                .id(9L)
                .employee(employee)
                .basicSalary(new BigDecimal("3000.00"))
                .effectiveDate(LocalDate.of(2026, 10, 1))
                .active(true)
                .currency("LKR")
                .build();
        PayrollRunRequestDto request = PayrollRunRequestDto.builder()
                .period("2026-10")
                .startDate(LocalDate.of(2026, 10, 1))
                .endDate(LocalDate.of(2026, 10, 31))
                .employeeIds(List.of(9L))
                .build();

        when(payrollRunRepository.existsByPeriod("2026-10")).thenReturn(false);
        when(employeeRepository.findAllById(List.of(9L))).thenReturn(List.of(employee));
        when(salaryStructureRepository.findByEmployeeIdAndActiveTrue(9L))
                .thenReturn(Optional.of(structure));
        when(calculationService.calculateForSalaryStructure(structure))
                .thenThrow(new PayrollProcessingException("Invalid payroll calculation"));

        assertThrows(PayrollProcessingException.class,
                () -> payrollService.triggerPayrollRun(request));
        verify(payrollRunRepository, never()).save(any());
    }

    @Test
    void testTriggerPayrollRun_AlreadyProcessed_ThrowsException() {
        PayrollRunRequestDto request = PayrollRunRequestDto.builder()
                .period("2026-10")
                .startDate(LocalDate.of(2026, 10, 1))
                .endDate(LocalDate.of(2026, 10, 31))
                .build();

        when(payrollRunRepository.existsByPeriod("2026-10")).thenReturn(true);

        assertThrows(PayrollProcessingException.class, () -> payrollService.triggerPayrollRun(request));
        verify(payrollRunRepository, never()).save(any());
    }

    @Test
    void testTriggerPayrollRun_InvalidDateRange_ThrowsException() {
        PayrollRunRequestDto request = PayrollRunRequestDto.builder()
                .period("2026-10")
                .startDate(LocalDate.of(2026, 10, 31))
                .endDate(LocalDate.of(2026, 10, 1)) // start after end
                .build();

        assertThrows(PayrollProcessingException.class, () -> payrollService.triggerPayrollRun(request));
    }

    @Test
    void testPayrollRunStatusTransitionsAndRejectsSkippingApproval() {
        Payslip payslip = Payslip.builder()
                .status("DRAFT")
                .unpaidLeaveDeductionStatus(UnpaidLeaveDeductionStatus.APPLIED)
                .build();
        PayrollRun run = PayrollRun.builder()
                .id(100L)
                .period("2026-10")
                .status(PayrollStatus.DRAFT)
                .payslips(List.of(payslip))
                .build();
        when(payrollRunRepository.findById(100L)).thenReturn(Optional.of(run));
        when(payrollRunRepository.save(any(PayrollRun.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertThrows(PayrollProcessingException.class,
                () -> payrollService.updatePayrollRunStatus(100L, PayrollStatus.PAID));

        PayrollRunResponseDto approved = payrollService.updatePayrollRunStatus(100L, PayrollStatus.APPROVED);
        assertEquals(PayrollStatus.APPROVED, approved.getStatus());
        assertEquals("APPROVED", payslip.getStatus());

        PayrollRunResponseDto paid = payrollService.updatePayrollRunStatus(100L, PayrollStatus.PAID);
        assertEquals(PayrollStatus.PAID, paid.getStatus());
        assertEquals("PAID", payslip.getStatus());
        assertNotNull(paid.getPaymentDate());
    }

    @Test
    void rejectsApprovalWhileUnpaidLeaveIsPending() {
        Payslip payslip = Payslip.builder()
                .status("DRAFT")
                .unpaidLeaveDeductionStatus(UnpaidLeaveDeductionStatus.PENDING)
                .build();
        PayrollRun run = PayrollRun.builder()
                .id(101L)
                .period("2026-10")
                .status(PayrollStatus.DRAFT)
                .payslips(List.of(payslip))
                .build();
        when(payrollRunRepository.findById(101L)).thenReturn(Optional.of(run));

        assertThrows(PayrollProcessingException.class,
                () -> payrollService.updatePayrollRunStatus(101L, PayrollStatus.APPROVED));
        verify(payrollRunRepository, never()).save(any());
    }

    @Test
    void rejectsPayrollWhenPeriodDatesDoNotMatchPeriod() {
        PayrollRunRequestDto request = PayrollRunRequestDto.builder()
                .period("2026-10")
                .startDate(LocalDate.of(2026, 11, 1))
                .endDate(LocalDate.of(2026, 11, 30))
                .build();

        assertThrows(PayrollProcessingException.class,
                () -> payrollService.triggerPayrollRun(request));
    }

    @Test
    void rejectsEmployeeWithoutAnActiveSalaryStructure() {
        Employee employee = new Employee();
        employee.setId(11L);
        employee.setActive(true);
        PayrollRunRequestDto request = PayrollRunRequestDto.builder()
                .period("2026-10")
                .startDate(LocalDate.of(2026, 10, 1))
                .endDate(LocalDate.of(2026, 10, 31))
                .employeeIds(List.of(11L))
                .build();

        when(payrollRunRepository.existsByPeriod("2026-10")).thenReturn(false);
        when(employeeRepository.findAllById(List.of(11L))).thenReturn(List.of(employee));
        when(salaryStructureRepository.findByEmployeeIdAndActiveTrue(11L)).thenReturn(Optional.empty());

        assertThrows(PayrollProcessingException.class,
                () -> payrollService.triggerPayrollRun(request));
    }

    @Test
    void rejectsFutureEffectiveSalaryStructure() {
        Employee employee = new Employee();
        employee.setId(12L);
        employee.setActive(true);
        SalaryStructure structure = SalaryStructure.builder()
                .employee(employee)
                .basicSalary(new BigDecimal("3000.00"))
                .currency("LKR")
                .effectiveDate(LocalDate.of(2026, 10, 15))
                .active(true)
                .build();
        PayrollRunRequestDto request = PayrollRunRequestDto.builder()
                .period("2026-10")
                .startDate(LocalDate.of(2026, 10, 1))
                .endDate(LocalDate.of(2026, 10, 31))
                .employeeIds(List.of(12L))
                .build();

        when(payrollRunRepository.existsByPeriod("2026-10")).thenReturn(false);
        when(employeeRepository.findAllById(List.of(12L))).thenReturn(List.of(employee));
        when(salaryStructureRepository.findByEmployeeIdAndActiveTrue(12L)).thenReturn(Optional.of(structure));

        assertThrows(PayrollProcessingException.class,
                () -> payrollService.triggerPayrollRun(request));
    }

    @Test
    void rejectsMixedCurrencyPayrollRun() {
        Employee employeeOne = new Employee();
        employeeOne.setId(13L);
        employeeOne.setActive(true);
        Employee employeeTwo = new Employee();
        employeeTwo.setId(14L);
        employeeTwo.setActive(true);

        SalaryStructure lkrStructure = SalaryStructure.builder()
                .employee(employeeOne)
                .basicSalary(new BigDecimal("3000.00"))
                .currency("LKR")
                .effectiveDate(LocalDate.of(2026, 10, 1))
                .active(true)
                .build();
        SalaryStructure usdStructure = SalaryStructure.builder()
                .employee(employeeTwo)
                .basicSalary(new BigDecimal("1000.00"))
                .currency("USD")
                .effectiveDate(LocalDate.of(2026, 10, 1))
                .active(true)
                .build();
        PayrollRunRequestDto request = PayrollRunRequestDto.builder()
                .period("2026-10")
                .startDate(LocalDate.of(2026, 10, 1))
                .endDate(LocalDate.of(2026, 10, 31))
                .employeeIds(List.of(13L, 14L))
                .build();

        when(payrollRunRepository.existsByPeriod("2026-10")).thenReturn(false);
        when(employeeRepository.findAllById(List.of(13L, 14L)))
                .thenReturn(List.of(employeeOne, employeeTwo));
        when(salaryStructureRepository.findByEmployeeIdAndActiveTrue(13L))
                .thenReturn(Optional.of(lkrStructure));
        when(salaryStructureRepository.findByEmployeeIdAndActiveTrue(14L))
                .thenReturn(Optional.of(usdStructure));
        when(calculationService.calculateForSalaryStructure(lkrStructure))
                .thenReturn(PayrollCalculationResult.builder()
                        .basicSalary(new BigDecimal("3000.00"))
                        .allowances(BigDecimal.ZERO)
                        .grossPay(new BigDecimal("3000.00"))
                        .taxAmount(BigDecimal.ZERO)
                        .deductionsAmount(BigDecimal.ZERO)
                        .totalDeductions(BigDecimal.ZERO)
                        .netPay(new BigDecimal("3000.00"))
                        .build());

        assertThrows(PayrollProcessingException.class,
                () -> payrollService.triggerPayrollRun(request));
    }

    @Test
    void rejectsWhenNoActiveEmployeesAreEligible() {
        PayrollRunRequestDto request = PayrollRunRequestDto.builder()
                .period("2026-10")
                .startDate(LocalDate.of(2026, 10, 1))
                .endDate(LocalDate.of(2026, 10, 31))
                .build();

        when(payrollRunRepository.existsByPeriod("2026-10")).thenReturn(false);
        when(employeeRepository.findAll()).thenReturn(List.of());

        assertThrows(PayrollProcessingException.class,
                () -> payrollService.triggerPayrollRun(request));
        verify(payrollRunRepository, never()).save(any());
    }

    @Test
    void rejectsMissingPayrollPeriod() {
        PayrollRunRequestDto request = PayrollRunRequestDto.builder()
                .startDate(LocalDate.of(2026, 10, 1))
                .endDate(LocalDate.of(2026, 10, 31))
                .build();

        assertThrows(PayrollProcessingException.class,
                () -> payrollService.triggerPayrollRun(request));
    }

    @Test
    void rejectsMalformedPayrollPeriod() {
        PayrollRunRequestDto request = PayrollRunRequestDto.builder()
                .period("2026-13")
                .startDate(LocalDate.of(2026, 10, 1))
                .endDate(LocalDate.of(2026, 10, 31))
                .build();

        assertThrows(PayrollProcessingException.class,
                () -> payrollService.triggerPayrollRun(request));
    }

    @Test
    void rejectsNullPayrollStatus() {
        assertThrows(PayrollProcessingException.class,
                () -> payrollService.updatePayrollRunStatus(100L, null));
    }

    @Test
    void translatesConcurrentDuplicatePeriodSaveToPayrollProcessingException() {
        Employee employee = new Employee();
        employee.setId(15L);
        employee.setActive(true);
        SalaryStructure structure = SalaryStructure.builder()
                .employee(employee)
                .basicSalary(new BigDecimal("3000.00"))
                .currency("LKR")
                .effectiveDate(LocalDate.of(2026, 10, 1))
                .active(true)
                .build();
        PayrollRunRequestDto request = PayrollRunRequestDto.builder()
                .period("2026-10")
                .startDate(LocalDate.of(2026, 10, 1))
                .endDate(LocalDate.of(2026, 10, 31))
                .employeeIds(List.of(15L))
                .build();

        when(payrollRunRepository.existsByPeriod("2026-10")).thenReturn(false);
        when(employeeRepository.findAllById(List.of(15L))).thenReturn(List.of(employee));
        when(salaryStructureRepository.findByEmployeeIdAndActiveTrue(15L))
                .thenReturn(Optional.of(structure));
        when(calculationService.calculateForSalaryStructure(structure))
                .thenReturn(PayrollCalculationResult.builder()
                        .basicSalary(new BigDecimal("3000.00"))
                        .allowances(BigDecimal.ZERO)
                        .grossPay(new BigDecimal("3000.00"))
                        .taxAmount(BigDecimal.ZERO)
                        .deductionsAmount(BigDecimal.ZERO)
                        .totalDeductions(BigDecimal.ZERO)
                        .netPay(new BigDecimal("3000.00"))
                        .build());
        when(payrollRunRepository.save(any(PayrollRun.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate period"));

        assertThrows(PayrollProcessingException.class,
                () -> payrollService.triggerPayrollRun(request));
    }
}
