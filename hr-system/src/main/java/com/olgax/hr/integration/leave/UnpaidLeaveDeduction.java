package com.olgax.hr.integration.leave;

import java.math.BigDecimal;
import java.util.List;

public record UnpaidLeaveDeduction(BigDecimal amount, List<String> sourceReferences) {
}
