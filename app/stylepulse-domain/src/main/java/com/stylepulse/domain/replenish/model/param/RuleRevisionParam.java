package com.stylepulse.domain.replenish.model.param;

import java.math.BigDecimal;

public record RuleRevisionParam(Long id, int version, boolean enabled, int priority, BigDecimal cycle,
                                BigDecimal growth, int moq, BigDecimal cap) {}
