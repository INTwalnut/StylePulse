package com.stylepulse.client.replenish.req;

import com.stylepulse.common.result.ResultDO;
import java.math.BigDecimal;

public record ReviseRuleRequestDTO(Long id, Integer version, Boolean enabled, Integer priority,
                                   BigDecimal cycle, BigDecimal growth, Integer moq, BigDecimal cap) {
    public ResultDO<Void> check() {
        if (id == null || id < 1 || version == null || version < 1 || enabled == null ||
            priority == null || priority < 0 || priority > 9999 || moq == null || moq < 1 || moq > 100000 ||
            !valid(cycle) || !valid(growth) || !valid(cap)) {
            return ResultDO.buildFailResult("PARAM_ERROR", "请检查版本、优先级、起订量和系数（0.01 至 10，最多两位小数）");
        }
        return ResultDO.buildSuccessResult();
    }

    private static boolean valid(BigDecimal value) {
        return value != null && value.signum() > 0 && value.compareTo(BigDecimal.TEN) <= 0 && value.scale() <= 2;
    }
}
