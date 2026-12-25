package com.olgax.hr.service;

import com.olgax.hr.dto.PayrollCalculationResult;
import com.olgax.hr.dto.PayrollRunRequestDto;
import com.olgax.hr.dto.PayrollRunResponseDto;
import com.olgax.hr.dto.PayslipResponseDto;
import com.olgax.hr.exception.PayrollProcessingException;
import com.olgax.hr.exception.ResourceNotFoundException;
import com.olgax.hr.model.Employee;
import com.olgax.hr.model.PayrollRun;
import com.olgax.hr.model.PayrollStatus;
import com.olgax.hr.model.PayrollConstants;
import com.olgax.hr.model.Payslip;
import com.olgax.hr.model.SalaryStructure;
import com.olgax.hr.model.UnpaidLeaveDeductionStatus;
import com.olgax.hr.repository.EmployeeRepository;
import com.olgax.hr.repository.PayrollRunRepository;
import com.olgax.hr.repository.PayslipRepository;
import com.olgax.hr.repository.SalaryStructureRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional
public class PayrollService {

    @Autowired
    private PayrollRunRepository payrollRunRepository;

    @Autowired
    private PayslipRepository payslipRepository;

    @Autowired
    private SalaryStructureRepository salaryStructureRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private PayrollCalculationService calculationService;

    /**
     * Triggers and executes a payroll run for a given period.
     * Computes payslips for each eligible employee using the PayrollCalculationService (v0.1).
     *
     * @param request details of the payroll run
     * @return the generated draft PayrollRunResponseDto
     */
    public PayrollRunResponseDto triggerPayrollRun(PayrollRunRequestDto request) {
        if (request.getPeriod() == null || request.getStartDate() == null || request.getEndDate() == null) {
            throw new PayrollProcessingException("Payroll period, start date, and end date are required");
        }
        if (request.getStartDate().isAfter(request.getEndDate())) {
            throw new PayrollProcessingException("Payroll start date cannot be after end date");
        }
        validatePeriodDates(request.getPeriod(), request.getStartDate(), request.getEndDate());

        if (payrollRunRepository.existsByPeriod(request.getPeriod())) {
            throw new PayrollProcessingException("Payroll has already been processed for period: " + request.getPeriod());
        }

        // Determine target employees
        List<Employee> targetEmployees;
        if (request.getEmployeeIds() != null && !request.getEmployeeIds().isEmpty()) {
            targetEmployees = employeeRepository.findAllById(request.getEmployeeIds());
            if (targetEmployees.size() != request.getEmployeeIds().stream().distinct().count()) {
                throw new PayrollProcessingException("One or more requested employees could not be found");
            }
            if (targetEmployees.stream().anyMatch(employee -> !employee.isActive())) {
                throw new PayrollProcessingException("Payroll can only be processed for active employees");
            }
        } else {
            // All active employees
            targetEmployees = employeeRepository.findAll().stream()
                    .filter(Employee::isActive)
                    .collect(Collectors.toList());
        }

        if (targetEmployees.isEmpty()) {
            throw new PayrollProcessingException("No active employees available to process payroll");
        }

        PayrollRun payrollRun = PayrollRun.builder()
                .period(request.getPeriod())
                .startDate(request.getStartDate())
                .endDate(request.getEndDate())
                .paymentDate(request.getPaymentDate())
                .status(PayrollStatus.DRAFT)
                .notes(request.getNotes())
                .processedAt(LocalDateTime.now())
                .payslips(new ArrayList<>())
                .build();

        BigDecimal sumBasic = BigDecimal.ZERO;
        BigDecimal sumAllowances = BigDecimal.ZERO;
        BigDecimal sumGross = BigDecimal.ZERO;
        BigDecimal sumTax = BigDecimal.ZERO;
        BigDecimal sumDeductions = BigDecimal.ZERO;
        BigDecimal sumNetPay = BigDecimal.ZERO;
        int processedCount = 0;
        Set<String> runCurrencies = new HashSet<>();
        List<Long> skippedEmployeeIds = new ArrayList<>();

        for (Employee employee : targetEmployees) {
            Optional<SalaryStructure> structureOpt = salaryStructureRepository
                    .findByEmployeeIdAndActiveTrue(employee.getId());

            if (structureOpt.isEmpty()) {
                skippedEmployeeIds.add(employee.getId());
                continue;
            }

            SalaryStructure structure = structureOpt.get();
            if (structure.getEffectiveDate() != null
                    && structure.getEffectiveDate().isAfter(request.getStartDate())) {
                throw new PayrollProcessingException(
                        "Salary structure effective date cannot be after the payroll start date for employee ID "
                                + employee.getId());
            }
            String currency = structure.getCurrency() == null || structure.getCurrency().isBlank()
                    ? PayrollConstants.DEFAULT_CURRENCY
                    : structure.getCurrency();
            runCurrencies.add(currency);
            if (runCurrencies.size() > 1) {
                throw new PayrollProcessingException(
                        "Payroll cannot mix currencies in a single run");
            }
            PayrollCalculationResult calc = calculationService.calculateForSalaryStructure(structure);

            Payslip payslip = Payslip.builder()
                    .employee(employee)
                    .basicSalary(calc.getBasicSalary())
                    .housingAllowance(structure.getHousingAllowance() != null ? structure.getHousingAllowance() : BigDecimal.ZERO)
                    .transportAllowance(structure.getTransportAllowance() != null ? structure.getTransportAllowance() : BigDecimal.ZERO)
                    .otherAllowances(structure.getOtherAllowances() != null ? structure.getOtherAllowances() : BigDecimal.ZERO)
                    .totalAllowances(calc.getAllowances())
                    .grossPay(calc.getGrossPay())
                    .taxAmount(calc.getTaxAmount())
                    .deductionsAmount(calc.getDeductionsAmount())
                    .unpaidLeaveDeductionAmount(calc.getUnpaidLeaveDeductionAmount())
                    .unpaidLeaveDeductionStatus(calc.getUnpaidLeaveDeductionStatus() == null
                            ? UnpaidLeaveDeductionStatus.PENDING : calc.getUnpaidLeaveDeductionStatus())
                    .totalDeductions(calc.getTotalDeductions())
                    .netPay(calc.getNetPay())
                    .currency(structure.getCurrency() == null || structure.getCurrency().isBlank()
                            ? PayrollConstants.DEFAULT_CURRENCY
                            : structure.getCurrency())
                    .status(PayrollStatus.DRAFT.name())
                    .generatedAt(LocalDateTime.now())
                    .build();

            payrollRun.addPayslip(payslip);

            sumBasic = sumBasic.add(calc.getBasicSalary());
            sumAllowances = sumAllowances.add(calc.getAllowances());
            sumGross = sumGross.add(calc.getGrossPay());
            sumTax = sumTax.add(calc.getTaxAmount());
            sumDeductions = sumDeductions.add(calc.getTotalDeductions());
            sumNetPay = sumNetPay.add(calc.getNetPay());
            processedCount++;
        }

        if (!skippedEmployeeIds.isEmpty()) {
            throw new PayrollProcessingException(
                    "No active salary structure found for employee IDs: " + skippedEmployeeIds);
        }

        if (processedCount == 0) {
            throw new PayrollProcessingException(
                    "No employees with an active SalaryStructure could be processed for period: " + request.getPeriod());
        }

        payrollRun.setTotalBasicSalary(sumBasic);
        payrollRun.setTotalAllowances(sumAllowances);
        payrollRun.setTotalGrossPay(sumGross);
        payrollRun.setTotalTax(sumTax);
        payrollRun.setTotalDeductions(sumDeductions);
        payrollRun.setTotalNetPay(sumNetPay);
        payrollRun.setTotalEmployees(processedCount);

        try {
            PayrollRun savedRun = payrollRunRepository.save(payrollRun);
            return mapToResponseDto(savedRun, true);
        } catch (DataIntegrityViolationException exception) {
            throw new PayrollProcessingException(
                    "Payroll has already been processed for period: " + request.getPeriod());
        }
    }

    public PayrollRunResponseDto updatePayrollRunStatus(Long id, PayrollStatus newStatus) {
        if (newStatus == null) {
            throw new PayrollProcessingException("Payroll status is required");
        }
        PayrollRun run = payrollRunRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("PayrollRun", "id", id));

        boolean validTransition = (run.getStatus() == PayrollStatus.DRAFT && newStatus == PayrollStatus.APPROVED)
                || (run.getStatus() == PayrollStatus.APPROVED && newStatus == PayrollStatus.PAID);
        if (!validTransition) {
            throw new PayrollProcessingException(
                    "Invalid payroll status transition from " + run.getStatus() + " to " + newStatus);
        }

        if ((newStatus == PayrollStatus.APPROVED || newStatus == PayrollStatus.PAID)
                && run.getPayslips() != null
                && run.getPayslips().stream().anyMatch(payslip ->
                payslip.getUnpaidLeaveDeductionStatus() == null
                        || payslip.getUnpaidLeaveDeductionStatus() == UnpaidLeaveDeductionStatus.PENDING)) {
            throw new PayrollProcessingException(
                    "Payroll cannot be approved or paid while unpaid-leave deductions are pending");
        }

        run.setStatus(newStatus);
        if (newStatus == PayrollStatus.PAID) {
            if (run.getPaymentDate() == null) {
                run.setPaymentDate(LocalDate.now());
            }
            run.getPayslips().forEach(payslip -> payslip.setStatus(PayrollStatus.PAID.name()));
        } else {
            run.getPayslips().forEach(payslip -> payslip.setStatus(PayrollStatus.APPROVED.name()));
        }
        return mapToResponseDto(payrollRunRepository.save(run), true);
    }

    @Transactional(readOnly = true)
    public List<PayrollRunResponseDto> getAllPayrollRuns() {
        return payrollRunRepository.findAllByOrderByProcessedAtDesc().stream()
                .map(run -> mapToResponseDto(run, false))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public PayrollRunResponseDto getPayrollRunById(Long id) {
        PayrollRun payrollRun = payrollRunRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("PayrollRun", "id", id));
        return mapToResponseDto(payrollRun, true);
    }

    @Transactional(readOnly = true)
    public List<PayslipResponseDto> getPayslipsByPayrollRunId(Long payrollRunId) {
        if (!payrollRunRepository.existsById(payrollRunId)) {
            throw new ResourceNotFoundException("PayrollRun", "id", payrollRunId);
        }
        return payslipRepository.findByPayrollRunId(payrollRunId).stream()
                .map(this::mapPayslipToDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public PayslipResponseDto getPayslipById(Long payslipId) {
        Payslip payslip = payslipRepository.findById(payslipId)
                .orElseThrow(() -> new ResourceNotFoundException("Payslip", "id", payslipId));
        return mapPayslipToDto(payslip);
    }

    @Transactional(readOnly = true)
    public List<PayslipResponseDto> getPayslipsByEmployeeId(Long employeeId) {
        if (!employeeRepository.existsById(employeeId)) {
            throw new ResourceNotFoundException("Employee", "id", employeeId);
        }
        return payslipRepository.findByEmployeeId(employeeId).stream()
                .map(this::mapPayslipToDto)
                .collect(Collectors.toList());
    }

    private void validatePeriodDates(String period, LocalDate startDate, LocalDate endDate) {
        try {
            YearMonth payrollPeriod = YearMonth.parse(period);
            YearMonth startPeriod = YearMonth.from(startDate);
            YearMonth endPeriod = YearMonth.from(endDate);
            if (!payrollPeriod.equals(startPeriod) || !payrollPeriod.equals(endPeriod)) {
                throw new PayrollProcessingException(
                        "Payroll start and end dates must fall within period: " + period);
            }
        } catch (java.time.format.DateTimeParseException exception) {
            throw new PayrollProcessingException("Payroll period must use YYYY-MM format");
        }
    }

    private PayrollRunResponseDto mapToResponseDto(PayrollRun run, boolean includePayslips) {
        List<PayslipResponseDto> payslipDtos = null;
        if (includePayslips && run.getPayslips() != null) {
            payslipDtos = run.getPayslips().stream()
                    .map(this::mapPayslipToDto)
                    .collect(Collectors.toList());
        }

        return PayrollRunResponseDto.builder()
                .id(run.getId())
                .period(run.getPeriod())
                .startDate(run.getStartDate())
                .endDate(run.getEndDate())
                .paymentDate(run.getPaymentDate())
                .status(run.getStatus())
                .totalBasicSalary(run.getTotalBasicSalary())
                .totalAllowances(run.getTotalAllowances())
                .totalGrossPay(run.getTotalGrossPay())
                .totalTax(run.getTotalTax())
                .totalDeductions(run.getTotalDeductions())
                .totalNetPay(run.getTotalNetPay())
                .totalEmployees(run.getTotalEmployees())
                .processedAt(run.getProcessedAt())
                .notes(run.getNotes())
                .payslips(payslipDtos)
                .build();
    }

    public PayslipResponseDto mapPayslipToDto(Payslip payslip) {
        Employee emp = payslip.getEmployee();
        String employeeName = emp != null ? emp.getFirstName() + " " + emp.getLastName() : "";
        String employeeEmail = emp != null ? emp.getEmail() : "";
        String departmentName = (emp != null && emp.getDepartment() != null) ? emp.getDepartment().getName() : null;
        String positionTitle = (emp != null && emp.getPosition() != null) ? emp.getPosition().getTitle() : null;
        String period = payslip.getPayrollRun() != null ? payslip.getPayrollRun().getPeriod() : null;
        Long payrollRunId = payslip.getPayrollRun() != null ? payslip.getPayrollRun().getId() : null;

        return PayslipResponseDto.builder()
                .id(payslip.getId())
                .payrollRunId(payrollRunId)
                .period(period)
                .employeeId(emp != null ? emp.getId() : null)
                .employeeName(employeeName)
                .employeeEmail(employeeEmail)
                .departmentName(departmentName)
                .positionTitle(positionTitle)
                .basicSalary(payslip.getBasicSalary())
                .housingAllowance(payslip.getHousingAllowance())
                .transportAllowance(payslip.getTransportAllowance())
                .otherAllowances(payslip.getOtherAllowances())
                .totalAllowances(payslip.getTotalAllowances())
                .grossPay(payslip.getGrossPay())
                .taxAmount(payslip.getTaxAmount())
                .deductionsAmount(payslip.getDeductionsAmount())
                .unpaidLeaveDeductionAmount(payslip.getUnpaidLeaveDeductionAmount())
                .unpaidLeaveDeductionStatus(payslip.getUnpaidLeaveDeductionStatus() == null
                        ? UnpaidLeaveDeductionStatus.PENDING : payslip.getUnpaidLeaveDeductionStatus())
                .totalDeductions(payslip.getTotalDeductions())
                .netPay(payslip.getNetPay())
                .currency(payslip.getCurrency())
                .generatedAt(payslip.getGeneratedAt())
                .status(payslip.getStatus())
                .build();
    }
}
