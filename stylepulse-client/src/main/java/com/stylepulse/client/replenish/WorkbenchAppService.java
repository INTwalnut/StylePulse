package com.stylepulse.client.replenish;

import com.stylepulse.client.common.ApplicationCmdService;
import com.stylepulse.client.replenish.req.ReviseRuleRequestDTO;
import com.stylepulse.client.style.req.AdjustStockRequestDTO;
import com.stylepulse.common.result.ResultDO;

public interface WorkbenchAppService extends ApplicationCmdService {
    ResultDO<Void> reviseRule(ReviseRuleRequestDTO request);
    ResultDO<Void> adjustStock(AdjustStockRequestDTO request);
}
