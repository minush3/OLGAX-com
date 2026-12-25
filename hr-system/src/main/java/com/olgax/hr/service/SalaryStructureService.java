package com.olgax.hr.service;

import com.olgax.hr.dto.*;
import com.olgax.hr.exception.PayrollProcessingException;
import com.olgax.hr.exception.ResourceNotFoundException;
import com.olgax.hr.model.Deduction;
import com.olgax.hr.model.DeductionType;
import com.olgax.hr.model.Employee;
import com.olgax.hr.model.PayrollConstants;
import com.olgax.hr.model.SalaryStructure;
import com.olgax.hr.repository.DeductionRepository;
import com.olgax.hr.repository.EmployeeRepository;
import com.olgax.hr.repository.SalaryStructureRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional
public class SalaryStructureService {

    @Autowired
    private SalaryStructureRepository salaryStructureRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private DeductionRepository deductionRepository;

    public SalaryStructureResponseDto createSalaryStructure(SalaryStructureRequestDto request) {
        validateDeductions(request.getDeductions());
        Employee employee = employeeRepository.findById(request.getEmployeeId())
                .orElseThrow(() -> new ResourceNotFoundException("Employee", "id", request.getEmployeeId()));

        // If marking active, deactivate any existing active salary structure for this employee
        if (Boolean.TRUE.equals(request.getActive())) {
            salaryStructureRepository.findByEmployeeIdAndActiveTrue(request.getEmployeeId())
                    .ifPresent(existing -> {
                        existing.setActive(false);
                        salaryStructureRepository.save(existing);
                    });
        }

        SalaryStructure salaryStructure = SalaryStructure.builder()
                .employee(employee)
                .basicSalary(request.getBasicSalary())
                .housingAllowance(request.getHousingAllowance() != null ? request.getHousingAllowance() : BigDecimal.ZERO)
                .transportAllowance(request.getTransportAllowance() != null ? request.getTransportAllowance() : BigDecimal.ZERO)
                .otherAllowances(request.getOtherAllowances() != null ? request.getOtherAllowances() : BigDecimal.ZERO)
                .currency(request.getCurrency() != null ? request.getCurrency() : PayrollConstants.DEFAULT_CURRENCY)
                .effectiveDate(request.getEffectiveDate())
                .active(request.getActive() != null ? request.getActive() : true)
                .deductions(new ArrayList<>())
                .build();

        if (request.getDeductions() != null && !request.getDeductions().isEmpty()) {
            for (DeductionRequestDto deductionDto : request.getDeductions()) {
                Deduction deduction = Deduction.builder()
                        .name(deductionDto.getName())
                        .type(deductionDto.getType())
                        .amount(deductionDto.getAmount() != null ? deductionDto.getAmount() : BigDecimal.ZERO)
                        .percentage(deductionDto.getPercentage())
                        .tax(deductionDto.isTax())
                        .description(deductionDto.getDescription())
                        .build();
                salaryStructure.addDeduction(deduction);
            }
        }

        SalaryStructure saved = salaryStructureRepository.save(salaryStructure);
        return mapToResponseDto(saved);
    }

    @Transactional(readOnly = true)
    public List<SalaryStructureResponseDto> getAllSalaryStructures(Boolean activeOnly) {
        List<SalaryStructure> list = Boolean.TRUE.equals(activeOnly)
                ? salaryStructureRepository.findAllByActiveTrue()
                : salaryStructureRepository.findAll();

        return list.stream()
                .map(this::mapToResponseDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public SalaryStructureResponseDto getSalaryStructureById(Long id) {
        SalaryStructure salaryStructure = salaryStructureRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("SalaryStructure", "id", id));
        return mapToResponseDto(salaryStructure);
    }

    @Transactional(readOnly = true)
    public SalaryStructureResponseDto getActiveSalaryStructureByEmployeeId(Long employeeId) {
        SalaryStructure salaryStructure = salaryStructureRepository.findByEmployeeIdAndActiveTrue(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Active SalaryStructure", "employeeId", employeeId));
        return mapToResponseDto(salaryStructure);
    }

    public SalaryStructureResponseDto updateSalaryStructure(Long id, SalaryStructureRequestDto request) {
        validateDeductions(request.getDeductions());
        SalaryStructure salaryStructure = salaryStructureRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("SalaryStructure", "id", id));

        // If employee is being updated, verify new employee exists
        if (!salaryStructure.getEmployee().getId().equals(request.getEmployeeId())) {
            Employee newEmployee = employeeRepository.findById(request.getEmployeeId())
                    .orElseThrow(() -> new ResourceNotFoundException("Employee", "id", request.getEmployeeId()));
            salaryStructure.setEmployee(newEmployee);
        }

        // Keep only one active structure when enabling or moving a structure to another employee.
        if (Boolean.TRUE.equals(request.getActive())) {
            salaryStructureRepository.findByEmployeeIdAndActiveTrue(request.getEmployeeId())
                    .filter(existing -> !existing.getId().equals(id))
                    .ifPresent(existing -> {
                        existing.setActive(false);
                        salaryStructureRepository.save(existing);
                    });
        }

        salaryStructure.setBasicSalary(request.getBasicSalary());
        salaryStructure.setHousingAllowance(request.getHousingAllowance() != null ? request.getHousingAllowance() : BigDecimal.ZERO);
        salaryStructure.setTransportAllowance(request.getTransportAllowance() != null ? request.getTransportAllowance() : BigDecimal.ZERO);
        salaryStructure.setOtherAllowances(request.getOtherAllowances() != null ? request.getOtherAllowances() : BigDecimal.ZERO);
        salaryStructure.setCurrency(request.getCurrency() != null ? request.getCurrency() : PayrollConstants.DEFAULT_CURRENCY);
        salaryStructure.setEffectiveDate(request.getEffectiveDate());
        salaryStructure.setActive(request.getActive() != null ? request.getActive() : true);

        // Update deductions if provided
        if (request.getDeductions() != null) {
            salaryStructure.getDeductions().clear();
            for (DeductionRequestDto deductionDto : request.getDeductions()) {
                Deduction deduction = Deduction.builder()
                        .name(deductionDto.getName())
                        .type(deductionDto.getType())
                        .amount(deductionDto.getAmount() != null ? deductionDto.getAmount() : BigDecimal.ZERO)
                        .percentage(deductionDto.getPercentage())
                        .tax(deductionDto.isTax())
                        .description(deductionDto.getDescription())
                        .build();
                salaryStructure.addDeduction(deduction);
            }
        }

        SalaryStructure updated = salaryStructureRepository.save(salaryStructure);
        return mapToResponseDto(updated);
    }

    public void deleteSalaryStructure(Long id) {
        if (!salaryStructureRepository.existsById(id)) {
            throw new ResourceNotFoundException("SalaryStructure", "id", id);
        }
        salaryStructureRepository.deleteById(id);
    }

    public DeductionResponseDto addDeduction(Long salaryStructureId, DeductionRequestDto deductionDto) {
        validateDeduction(deductionDto);
        SalaryStructure salaryStructure = salaryStructureRepository.findById(salaryStructureId)
                .orElseThrow(() -> new ResourceNotFoundException("SalaryStructure", "id", salaryStructureId));

        Deduction deduction = Deduction.builder()
                .name(deductionDto.getName())
                .type(deductionDto.getType())
                .amount(deductionDto.getAmount() != null ? deductionDto.getAmount() : BigDecimal.ZERO)
                .percentage(deductionDto.getPercentage())
                .tax(deductionDto.isTax())
                .description(deductionDto.getDescription())
                .build();

        salaryStructure.addDeduction(deduction);
        Deduction savedDeduction = deductionRepository.save(deduction);

        return mapDeductionToDto(savedDeduction);
    }

    @Transactional(readOnly = true)
    public List<DeductionResponseDto> getDeductions(Long salaryStructureId) {
        if (!salaryStructureRepository.existsById(salaryStructureId)) {
            throw new ResourceNotFoundException("SalaryStructure", "id", salaryStructureId);
        }
        return deductionRepository.findBySalaryStructureId(salaryStructureId).stream()
                .map(this::mapDeductionToDto)
                .collect(Collectors.toList());
    }

    public DeductionResponseDto updateDeduction(
            Long salaryStructureId, Long deductionId, DeductionRequestDto request) {
        validateDeduction(request);
        SalaryStructure salaryStructure = salaryStructureRepository.findById(salaryStructureId)
                .orElseThrow(() -> new ResourceNotFoundException("SalaryStructure", "id", salaryStructureId));
        Deduction deduction = findDeductionForStructure(salaryStructure, deductionId);

        deduction.setName(request.getName());
        deduction.setType(request.getType());
        deduction.setAmount(request.getAmount() != null ? request.getAmount() : BigDecimal.ZERO);
        deduction.setPercentage(request.getPercentage());
        deduction.setTax(request.isTax());
        deduction.setDescription(request.getDescription());
        return mapDeductionToDto(deductionRepository.save(deduction));
    }

    public void removeDeduction(Long salaryStructureId, Long deductionId) {
        SalaryStructure salaryStructure = salaryStructureRepository.findById(salaryStructureId)
                .orElseThrow(() -> new ResourceNotFoundException("SalaryStructure", "id", salaryStructureId));

        Deduction deduction = findDeductionForStructure(salaryStructure, deductionId);

        salaryStructure.removeDeduction(deduction);
        deductionRepository.delete(deduction);
    }

    private Deduction findDeductionForStructure(SalaryStructure salaryStructure, Long deductionId) {
        Deduction deduction = deductionRepository.findById(deductionId)
                .orElseThrow(() -> new ResourceNotFoundException("Deduction", "id", deductionId));
        if (deduction.getSalaryStructure() == null
                || !salaryStructure.getId().equals(deduction.getSalaryStructure().getId())) {
            throw new ResourceNotFoundException("Deduction", "id", deductionId);
        }
        return deduction;
    }

    public SalaryStructureResponseDto mapToResponseDto(SalaryStructure entity) {
        List<DeductionResponseDto> deductionDtos = entity.getDeductions() != null
                ? entity.getDeductions().stream().map(this::mapDeductionToDto).collect(Collectors.toList())
                : new ArrayList<>();

        Employee emp = entity.getEmployee();
        String employeeName = emp != null ? emp.getFirstName() + " " + emp.getLastName() : "";
        String employeeEmail = emp != null ? emp.getEmail() : "";

        return SalaryStructureResponseDto.builder()
                .id(entity.getId())
                .employeeId(emp != null ? emp.getId() : null)
                .employeeName(employeeName)
                .employeeEmail(employeeEmail)
                .basicSalary(entity.getBasicSalary())
                .housingAllowance(entity.getHousingAllowance())
                .transportAllowance(entity.getTransportAllowance())
                .otherAllowances(entity.getOtherAllowances())
                .totalAllowances(entity.getTotalAllowances())
                .grossSalary(entity.getGrossSalary())
                .currency(entity.getCurrency())
                .effectiveDate(entity.getEffectiveDate())
                .active(entity.isActive())
                .deductions(deductionDtos)
                .build();
    }

    private DeductionResponseDto mapDeductionToDto(Deduction deduction) {
        return DeductionResponseDto.builder()
                .id(deduction.getId())
                .name(deduction.getName())
                .type(deduction.getType())
                .amount(deduction.getAmount())
                .percentage(deduction.getPercentage())
                .tax(deduction.isTax())
                .description(deduction.getDescription())
                .build();
    }

    private void validateDeductions(List<DeductionRequestDto> deductions) {
        if (deductions != null) {
            deductions.forEach(this::validateDeduction);
        }
    }

    private void validateDeduction(DeductionRequestDto deduction) {
        if (deduction == null || deduction.getType() == null) {
            throw new PayrollProcessingException("Deduction type is required");
        }
        if (deduction.getType() == DeductionType.PERCENTAGE
                && (deduction.getPercentage() == null
                || deduction.getPercentage().compareTo(BigDecimal.ZERO) < 0
                || deduction.getPercentage().compareTo(BigDecimal.valueOf(100)) > 0)) {
            throw new PayrollProcessingException("Percentage deductions require a percentage between 0 and 100");
        }
        if (deduction.getType() == DeductionType.FIXED) {
            if (deduction.getAmount() == null) {
                throw new PayrollProcessingException("Fixed deduction amount is required");
            }
            if (deduction.getAmount().compareTo(BigDecimal.ZERO) < 0) {
                throw new PayrollProcessingException("Fixed deduction amount cannot be negative");
            }
        }
    }
}
