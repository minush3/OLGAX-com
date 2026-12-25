package com.olgax.hr.service;

import com.olgax.hr.dto.SalaryStructureRequestDto;
import com.olgax.hr.dto.DeductionRequestDto;
import com.olgax.hr.exception.PayrollProcessingException;
import com.olgax.hr.model.DeductionType;
import com.olgax.hr.model.Employee;
import com.olgax.hr.model.SalaryStructure;
import com.olgax.hr.repository.DeductionRepository;
import com.olgax.hr.repository.EmployeeRepository;
import com.olgax.hr.repository.SalaryStructureRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

class SalaryStructureServiceTest {
    @Mock
    private SalaryStructureRepository salaryStructureRepository;

    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private DeductionRepository deductionRepository;

    @InjectMocks
    private SalaryStructureService salaryStructureService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void movingAnActiveStructureDeactivatesTheNewEmployeesExistingStructure() {
        Employee previousEmployee = employee(1L);
        Employee newEmployee = employee(2L);
        SalaryStructure movingStructure = structure(10L, previousEmployee);
        SalaryStructure existingStructure = structure(20L, newEmployee);

        when(salaryStructureRepository.findById(10L)).thenReturn(Optional.of(movingStructure));
        when(employeeRepository.findById(2L)).thenReturn(Optional.of(newEmployee));
        when(salaryStructureRepository.findByEmployeeIdAndActiveTrue(2L))
                .thenReturn(Optional.of(existingStructure));
        when(salaryStructureRepository.save(any(SalaryStructure.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        SalaryStructureRequestDto request = new SalaryStructureRequestDto();
        request.setEmployeeId(2L);
        request.setBasicSalary(new BigDecimal("2000.00"));
        request.setEffectiveDate(LocalDate.of(2026, 12, 1));
        request.setActive(true);

        salaryStructureService.updateSalaryStructure(10L, request);

        assertSame(newEmployee, movingStructure.getEmployee());
        assertTrue(movingStructure.isActive());
        assertFalse(existingStructure.isActive());
    }

    @Test
    void rejectsPercentageDeductionAboveOneHundred() {
        DeductionRequestDto deduction = DeductionRequestDto.builder()
                .name("Invalid percentage")
                .type(DeductionType.PERCENTAGE)
                .percentage(new BigDecimal("100.01"))
                .build();

        assertThrows(PayrollProcessingException.class,
                () -> salaryStructureService.createSalaryStructure(
                        SalaryStructureRequestDto.builder()
                                .employeeId(1L)
                                .basicSalary(new BigDecimal("1000.00"))
                                .effectiveDate(LocalDate.of(2026, 12, 1))
                                .deductions(java.util.List.of(deduction))
                                .build()));
    }

    @Test
    void rejectsFixedDeductionWithNegativeAmount() {
        DeductionRequestDto deduction = DeductionRequestDto.builder()
                .name("Invalid fixed")
                .type(DeductionType.FIXED)
                .amount(new BigDecimal("-10.00"))
                .build();

        assertThrows(PayrollProcessingException.class,
                () -> salaryStructureService.createSalaryStructure(
                        SalaryStructureRequestDto.builder()
                                .employeeId(1L)
                                .basicSalary(new BigDecimal("1000.00"))
                                .effectiveDate(LocalDate.of(2026, 12, 1))
                                .deductions(java.util.List.of(deduction))
                                .build()));
    }

    @Test
    void rejectsFixedDeductionWithMissingAmount() {
        DeductionRequestDto deduction = DeductionRequestDto.builder()
                .name("Missing fixed amount")
                .type(DeductionType.FIXED)
                .build();

        assertThrows(PayrollProcessingException.class,
                () -> salaryStructureService.createSalaryStructure(
                        SalaryStructureRequestDto.builder()
                                .employeeId(1L)
                                .basicSalary(new BigDecimal("1000.00"))
                                .effectiveDate(LocalDate.of(2026, 12, 1))
                                .deductions(java.util.List.of(deduction))
                                .build()));
    }

    private Employee employee(Long id) {
        Employee employee = new Employee();
        employee.setId(id);
        employee.setFirstName("Test");
        employee.setLastName("Employee");
        employee.setEmail("employee-" + id + "@example.test");
        return employee;
    }

    private SalaryStructure structure(Long id, Employee employee) {
        return SalaryStructure.builder()
                .id(id)
                .employee(employee)
                .basicSalary(new BigDecimal("1000.00"))
                .housingAllowance(BigDecimal.ZERO)
                .transportAllowance(BigDecimal.ZERO)
                .otherAllowances(BigDecimal.ZERO)
                .currency("LKR")
                .effectiveDate(LocalDate.of(2026, 1, 1))
                .active(true)
                .deductions(new ArrayList<>())
                .build();
    }
}
