package com.xhr.medsdata.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** 按当前生效方案及现有库存估算的完整日用量。 */
public record StockCoverageView(LocalDate date, List<PersonCoverage> persons) {
    public record PersonCoverage(Long personId, String personName, Long days, String reason,
                                 List<DrugCoverage> drugs) { }

    public record DrugCoverage(Long drugId, String drugName, BigDecimal quantity, BigDecimal dailyDose,
                               String unit, Long days, String reason) { }
}
