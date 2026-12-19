package com.stylepulse.client.style.req;

import com.stylepulse.common.result.ResultDO;
import java.util.Map;

public record AdjustStockRequestDTO(Long styleId, Integer version, Map<Long, Integer> stocks) {
    public ResultDO<Void> check() {
        if (styleId == null || version == null || stocks == null || stocks.isEmpty()
                || stocks.values().stream().anyMatch(q -> q == null || q < 0 || q > 1000000)) {
            return ResultDO.buildFailResult("PARAM_ERROR", "请填写有效的款式、版本及非负库存");
        }
        return ResultDO.buildSuccessResult();
    }
}
