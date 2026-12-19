package com.stylepulse.application.replenish.scenario;

import com.stylepulse.application.replenish.assembler.ReplenishAssembler;
import com.stylepulse.application.style.assembler.StyleAssembler;
import com.stylepulse.client.replenish.WorkbenchQueryAppService;
import com.stylepulse.client.replenish.res.WorkbenchDTO;
import com.stylepulse.common.result.ResultDO;
import com.stylepulse.domain.capacity.repository.CapacityRepository;
import com.stylepulse.domain.insight.model.param.ShadowCompareParam;
import com.stylepulse.domain.insight.service.ShadowCompareDomainService;
import com.stylepulse.domain.metric.model.param.SalesWindowQuery;
import com.stylepulse.domain.metric.repository.SalesWatermarkRepository;
import com.stylepulse.domain.replenish.model.aggregate.ReplenishRuleAggregate;
import com.stylepulse.domain.replenish.model.param.DecisionQuery;
import com.stylepulse.domain.replenish.repository.ReplenishDecisionRepository;
import com.stylepulse.domain.replenish.repository.ReplenishRuleRepository;
import com.stylepulse.domain.style.repository.StyleRepository;
import com.stylepulse.model.metric.WindowSpec;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

@Service
public class WorkbenchQueryAppServiceImpl implements WorkbenchQueryAppService {
    private final StyleRepository styles;
    private final ReplenishDiagnosisSupport diagnosis;
    private final SalesWatermarkRepository metrics;
    private final ReplenishDecisionRepository decisions;
    private final ReplenishRuleRepository rules;
    private final CapacityRepository capacity;
    private final ShadowCompareDomainService comparison;
    private final boolean demo;

    public WorkbenchQueryAppServiceImpl(StyleRepository styles, ReplenishDiagnosisSupport diagnosis,
            SalesWatermarkRepository metrics, ReplenishDecisionRepository decisions,
            ReplenishRuleRepository rules, CapacityRepository capacity, ShadowCompareDomainService comparison,
            Environment environment) {
        this.styles = styles;
        this.diagnosis = diagnosis;
        this.metrics = metrics;
        this.decisions = decisions;
        this.rules = rules;
        this.capacity = capacity;
        this.comparison = comparison;
        this.demo = environment.matchesProfiles("demo");
    }

    @Override
    public ResultDO<WorkbenchDTO> overview() {
        long now = System.currentTimeMillis();
        var rows = styles.queryByStages(List.of(), 200);
        if (!rows.isSuccess()) return failure(rows);
        var summaries = new ArrayList<WorkbenchDTO.Style>();
        long since = WindowSpec.bucketOf(now - WindowSpec.DEFAULT_WINDOW_DAYS * 86400000L);
        for (var style : rows.getData()) {
            var buckets = metrics.readBuckets(new SalesWindowQuery(style.getId(),
                    WindowSpec.bucketOf(now - 7L * 86400000), WindowSpec.bucketOf(now)));
            if (!buckets.isSuccess()) return failure(buckets);
            int sales = buckets.getData().entrySet().stream().filter(e -> e.getKey() >= since)
                    .mapToInt(e -> e.getValue()).sum();
            var result = diagnosis.diagnose(style, sales);
            if (!result.isSuccess()) return failure(result);
            var d = result.getData();
            summaries.add(new WorkbenchDTO.Style(StyleAssembler.toStyleDetailDTO(style),
                    ReplenishAssembler.toDiagnoseDTO(style.getId(), d), sales, d.getFormulaTrace(), d.getMoq(),
                    style.canOpenDecision(), buckets.getData()));
        }
        var query = new DecisionQuery();
        query.setLimit(500);
        var orders = decisions.queryList(query);
        if (!orders.isSuccess()) return failure(orders);
        var schedule = capacity.querySchedule();
        if (!schedule.isSuccess()) return failure(schedule);
        var configs = rules.queryAll();
        if (!configs.isSuccess()) return failure(configs);
        var orderViews = orders.getData().stream().filter(d -> !d.isShadow()).map(d ->
            new WorkbenchDTO.Decision(d.getId(), d.getStyleId(), d.getRound(), d.getStatus().name(),
                d.getTotalQty(), d.getRuleCode(), d.getRuleVersion(), d.getTriggerSource(),
                d.getItems().stream().map(i -> new WorkbenchDTO.Line(i.getSkuId(), i.getColorCode(),
                        i.getSizeCode(), i.qtyValue())).toList())).toList();
        var slots = schedule.getData().stream().map(s ->
            new WorkbenchDTO.Slot(s.factoryId(), s.lineId(), s.date(), s.total(),
                s.holds().stream().map(h -> new WorkbenchDTO.Hold(h.id(), h.decisionId(),
                    h.status(), h.qty(), h.expireAt() == null ? null : h.expireAt().toString())).toList())).toList();
        return ResultDO.buildSuccessResult(new WorkbenchDTO(now, ZoneId.systemDefault().getId(),
                LocalDate.now().toString(), demo, summaries, orderViews, slots,
                configs.getData().stream().map(this::ruleView).toList()));
    }

    private WorkbenchDTO.Rule ruleView(ReplenishRuleAggregate r) {
        var e = r.getRuleEntity();
        return new WorkbenchDTO.Rule(r.getId(), r.getRuleCode(), r.getRuleVersion(), r.isAvailable(),
                r.priorityValue(), e.getCycleFactor(), e.getGrowthFactor(), e.getMoq(), e.getMaxMultiplier(),
                List.copyOf(e.getCategoryIds()), e.getPriceBands().stream().map(Enum::name).toList(),
                e.getAgeDayRange().getMin(), e.getAgeDayRange().getMax(), e.getDosRange().getMin(),
                e.getDosRange().getMax(), e.getSellThroughRange().getMin(), e.getSellThroughRange().getMax());
    }

    @Override
    public ResultDO<WorkbenchDTO.Comparison> compare(int liveQty, int shadowQty) {
        if (liveQty < 0 || shadowQty < 0) return ResultDO.buildFailResult("PARAM_ERROR", "数量不可为负");
        var param = new ShadowCompareParam();
        param.setLiveQty(liveQty);
        param.setShadowQty(shadowQty);
        var result = comparison.compare(param);
        if (!result.isSuccess()) return failure(result);
        var d = result.getData();
        return ResultDO.buildSuccessResult(new WorkbenchDTO.Comparison(d.getDiffQty(), d.getDiffRate(),
                d.getVerdict(), d.needsManualReview()));
    }

    private static <T> ResultDO<T> failure(ResultDO<?> r) {
        return ResultDO.buildFailResult(r.getCode(), r.getMsg());
    }
}
