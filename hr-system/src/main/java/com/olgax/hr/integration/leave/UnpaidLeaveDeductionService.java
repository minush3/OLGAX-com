package com.olgax.hr.integration.leave;

import com.olgax.hr.model.Employee;
import com.olgax.hr.model.PayrollRun;
import com.olgax.hr.model.SalaryStructure;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class UnpaidLeaveDeductionService {
    private final ObjectProvider<ApprovedUnpaidLeaveProvider> leaveProvider;
    private final ObjectProvider<UnpaidLeaveDeductionPolicy> deductionPolicy;

    public UnpaidLeaveDeductionService(
            ObjectProvider<ApprovedUnpaidLeaveProvider> leaveProvider,
            ObjectProvider<UnpaidLeaveDeductionPolicy> deductionPolicy) {
        this.leaveProvider = leaveProvider;
        this.deductionPolicy = deductionPolicy;
    }

    public UnpaidLeaveDeduction calculate(
            Employee employee,
            PayrollRun payrollRun,
            SalaryStructure salaryStructure) {
        ApprovedUnpaidLeaveProvider provider = leaveProvider.getIfAvailable();
        if (provider == null) {
            throw new UnpaidLeaveProviderException(
                    UnpaidLeaveProviderException.Category.PENDING_API_CONTRACT,
                    "Unpaid-leave deductions are pending the Leave module API contract.");
        }
        UnpaidLeaveDeductionPolicy policy = deductionPolicy.getIfAvailable();
        if (policy == null) {
            throw new UnpaidLeaveProviderException(
                    UnpaidLeaveProviderException.Category.PENDING_POLICY,
                    "Unpaid-leave deductions are pending an approved calculation policy.");
        }

        List<ApprovedUnpaidLeavePeriod> leavePeriods = provider.findApprovedUnpaidLeave(
                employee.getId(),
                payrollRun.getStartDate(),
                payrollRun.getEndDate());
        validateLeavePeriods(leavePeriods);

        BigDecimal amount = policy.calculate(
                leavePeriods,
                salaryStructure,
                payrollRun.getStartDate(),
                payrollRun.getEndDate());
        if (amount == null || amount.signum() < 0) {
            throw new UnpaidLeaveProviderException(
                    UnpaidLeaveProviderException.Category.INVALID_RESPONSE,
                    "Unpaid-leave policy returned an invalid deduction amount.");
        }
        return new UnpaidLeaveDeduction(
                amount,
                leavePeriods.stream().map(ApprovedUnpaidLeavePeriod::sourceReference).toList());
    }

    private void validateLeavePeriods(List<ApprovedUnpaidLeavePeriod> leavePeriods) {
        if (leavePeriods == null) {
            throw new UnpaidLeaveProviderException(
                    UnpaidLeaveProviderException.Category.INVALID_RESPONSE,
                    "Leave provider returned no result.");
        }
        Set<String> sourceReferences = new HashSet<>();
        for (ApprovedUnpaidLeavePeriod period : leavePeriods) {
            if (period == null || period.sourceReference() == null || period.sourceReference().isBlank()) {
                throw new UnpaidLeaveProviderException(
                        UnpaidLeaveProviderException.Category.INVALID_RESPONSE,
                        "Leave provider returned a record without a stable source reference.");
            }
            if (!sourceReferences.add(period.sourceReference())) {
                throw new UnpaidLeaveProviderException(
                        UnpaidLeaveProviderException.Category.INVALID_RESPONSE,
                        "Leave provider returned the same source reference more than once.");
            }
        }
    }
}
