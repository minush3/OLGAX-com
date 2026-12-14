package com.olgax.hr.integration.leave;

import com.olgax.hr.model.SalaryStructure;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface UnpaidLeaveDeductionPolicy {
    BigDecimal calculate(
            List<ApprovedUnpaidLeavePeriod> leavePeriods,
            SalaryStructure salaryStructure,
            LocalDate payrollStartDate,
            LocalDate payrollEndDate);
}
