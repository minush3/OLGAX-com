package com.olgax.hr.integration.leave;

import java.time.LocalDate;
import java.util.List;

public interface ApprovedUnpaidLeaveProvider {
    List<ApprovedUnpaidLeavePeriod> findApprovedUnpaidLeave(
            Long employeeId,
            LocalDate payrollStartDate,
            LocalDate payrollEndDate);
}
