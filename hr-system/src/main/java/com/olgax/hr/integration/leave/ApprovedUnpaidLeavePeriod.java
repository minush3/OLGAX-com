package com.olgax.hr.integration.leave;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ApprovedUnpaidLeavePeriod(
        String sourceReference,
        LocalDate startDate,
        LocalDate endDate,
        BigDecimal quantity,
        String quantityUnit) {
}
