package com.stylepulse.client.replenish.res;

import com.stylepulse.client.style.res.QueryStyleDetailResponseDTO;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** 看板快照。时间桶使用 epoch 毫秒，规则动销率上下限为基点。 */
public record WorkbenchDTO(long asOf, String zone, String today, boolean demo, List<Style> styles,
                           List<Decision> decisions, List<Slot> slots, List<Rule> rules) {
    public record Style(QueryStyleDetailResponseDTO detail, DiagnoseStyleResponseDTO diagnosis,
                        int windowSales, String formula, int moq, boolean canOpen, Map<Long, Integer> buckets) {}
    public record Decision(Long id, Long styleId, int round, String status, int totalQty, String ruleCode,
                           int ruleVersion, String source, List<Line> items) {}
    public record Line(Long skuId, String color, String size, int qty) {}
    public record Slot(Long factoryId, Long lineId, String date, int total, List<Hold> holds) {}
    public record Hold(String id, Long decisionId, String status, int qty, String expireAt) {}
    public record Rule(Long id, String code, int version, boolean enabled, int priority, BigDecimal cycle,
                       BigDecimal growth, int moq, BigDecimal cap, List<Long> categories, List<String> bands,
                       int ageMin, int ageMax, int dosMin, int dosMax, int sellMin, int sellMax) {}
    public record Comparison(int diffQty, double diffRate, String verdict, boolean review) {}
}
