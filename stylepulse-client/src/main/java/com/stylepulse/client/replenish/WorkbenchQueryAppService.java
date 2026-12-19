package com.stylepulse.client.replenish;

import com.stylepulse.client.common.ApplicationQueryService;
import com.stylepulse.client.replenish.res.WorkbenchDTO;
import com.stylepulse.common.result.ResultDO;

public interface WorkbenchQueryAppService extends ApplicationQueryService {
    ResultDO<WorkbenchDTO> overview();
    ResultDO<WorkbenchDTO.Comparison> compare(int liveQty, int shadowQty);
}
