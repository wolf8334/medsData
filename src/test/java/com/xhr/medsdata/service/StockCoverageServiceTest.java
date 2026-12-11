package com.xhr.medsdata.service;

import com.xhr.medsdata.domain.Person;
import com.xhr.medsdata.domain.StockView;
import com.xhr.medsdata.domain.Views.PlanItemView;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StockCoverageServiceTest {
    private static final Person PERSON = new Person(1L, "本人", "ENABLED", "", LocalDateTime.now(), LocalDateTime.now());

    private static PlanItemView dose(long drugId, String period, String amount, String unit) {
        return new PlanItemView(1L, drugId, "药" + drugId, "", period, period,
                new BigDecimal(amount), unit, 0, "");
    }

    private static StockView stock(long drugId, String quantity, String unit) {
        return new StockView(drugId, "药" + drugId, "", unit, "", BigDecimal.ZERO,
                new BigDecimal(quantity), null, false, "ENABLED");
    }

    @Test
    void sumsMorningAndEveningAndUsesShortestDrugCoverage() {
        var result = StockCoverageService.calculate(PERSON,
                List.of(dose(10, "EARLY", "1", "片"), dose(10, "EVENING", "0.5", "片"),
                        dose(20, "EARLY", "1", "粒")),
                Map.of(10L, stock(10, "9", "片"), 20L, stock(20, "4", "粒")));
        assertEquals(4L, result.days());
        assertEquals(new BigDecimal("1.5"), result.drugs().getFirst().dailyDose());
        assertEquals(6L, result.drugs().getFirst().days());
        assertEquals(4L, result.drugs().get(1).days());
    }

    @Test
    void treatsDoseAndStockAsTheSameCountingUnit() {
        var result = StockCoverageService.calculate(PERSON,
                List.of(dose(10, "EARLY", "1", "粒")), Map.of(10L, stock(10, "30", "片")));
        assertEquals(30L, result.days());
        assertEquals(30L, result.drugs().getFirst().days());
    }

    @Test
    void zeroStockMeansZeroCompleteDays() {
        var result = StockCoverageService.calculate(PERSON,
                List.of(dose(10, "EARLY", "1", "片")), Map.of(10L, stock(10, "0", "片")));
        assertEquals(0L, result.days());
    }
}
