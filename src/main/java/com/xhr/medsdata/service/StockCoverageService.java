package com.xhr.medsdata.service;

import com.xhr.medsdata.domain.Person;
import com.xhr.medsdata.domain.Plan;
import com.xhr.medsdata.domain.StockCoverageView;
import com.xhr.medsdata.domain.StockView;
import com.xhr.medsdata.domain.Views.PlanItemView;
import com.xhr.medsdata.repository.PersonRepository;
import com.xhr.medsdata.repository.PlanItemRepository;
import com.xhr.medsdata.repository.StockRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class StockCoverageService {
    private final PersonRepository personRepository;
    private final PlanService planService;
    private final PlanItemRepository planItemRepository;
    private final StockRepository stockRepository;

    public StockCoverageService(PersonRepository personRepository, PlanService planService,
                                PlanItemRepository planItemRepository, StockRepository stockRepository) {
        this.personRepository = personRepository;
        this.planService = planService;
        this.planItemRepository = planItemRepository;
        this.stockRepository = stockRepository;
    }

    public StockCoverageView current() {
        LocalDate date = LocalDate.now();
        Map<Long, StockView> stocks = stockRepository.findAllViews().stream()
                .collect(Collectors.toMap(StockView::drugId, Function.identity()));
        List<StockCoverageView.PersonCoverage> persons = new ArrayList<>();
        for (Person person : personRepository.findAll("ENABLED")) {
            Plan plan = planService.effectivePlan(person.id(), date).orElse(null);
            if (plan == null) {
                persons.add(new StockCoverageView.PersonCoverage(person.id(), person.name(), null,
                        "当前没有生效的用药方案", List.of()));
                continue;
            }
            persons.add(calculate(person, planItemRepository.findViews(plan.id()), stocks));
        }
        return new StockCoverageView(date, persons);
    }

    static StockCoverageView.PersonCoverage calculate(Person person, List<PlanItemView> items,
                                                       Map<Long, StockView> stocks) {
        Map<Long, List<PlanItemView>> byDrug = new LinkedHashMap<>();
        for (PlanItemView item : items) byDrug.computeIfAbsent(item.drugId(), ignored -> new ArrayList<>()).add(item);
        if (byDrug.isEmpty()) return new StockCoverageView.PersonCoverage(person.id(), person.name(), null,
                "当前方案没有用药明细", List.of());

        List<StockCoverageView.DrugCoverage> drugs = new ArrayList<>();
        Long personDays = null;
        boolean incomplete = false;
        for (var entry : byDrug.entrySet()) {
            StockView stock = stocks.get(entry.getKey());
            List<PlanItemView> doses = entry.getValue();
            BigDecimal daily = doses.stream().map(PlanItemView::dose).reduce(BigDecimal.ZERO, BigDecimal::add);
            String name = stock == null ? doses.getFirst().drugName() : stock.drugName();
            String unit = stock == null ? doses.getFirst().doseUnit() : stock.stockUnit();
            BigDecimal quantity = stock == null ? BigDecimal.ZERO : stock.quantity();
            String reason = null;
            if (stock == null) reason = "药品库存信息缺失";
            else if (daily.signum() <= 0) reason = "每日用量无效";
            Long days = reason == null ? quantity.max(BigDecimal.ZERO).divideToIntegralValue(daily).longValue() : null;
            if (days == null) incomplete = true;
            else personDays = personDays == null ? days : Math.min(personDays, days);
            drugs.add(new StockCoverageView.DrugCoverage(entry.getKey(), name, quantity, daily, unit, days, reason));
        }
        return new StockCoverageView.PersonCoverage(person.id(), person.name(), incomplete ? null : personDays,
                incomplete ? "部分药品无法估算，请检查单位和库存" : null, drugs);
    }
}
