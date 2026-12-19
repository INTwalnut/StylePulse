package com.stylepulse.adaptor.replenish.input;

import com.stylepulse.client.replenish.WorkbenchAppService;
import com.stylepulse.client.replenish.WorkbenchQueryAppService;
import com.stylepulse.client.replenish.req.ReviseRuleRequestDTO;
import com.stylepulse.client.replenish.res.WorkbenchDTO;
import com.stylepulse.client.style.req.AdjustStockRequestDTO;
import com.stylepulse.common.result.ResultDO;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/workbench")
public class WorkbenchController {
    private final WorkbenchQueryAppService query;
    private final WorkbenchAppService commands;

    public WorkbenchController(WorkbenchQueryAppService query, WorkbenchAppService commands) {
        this.query = query;
        this.commands = commands;
    }

    @GetMapping
    public ResultDO<WorkbenchDTO> overview() {
        return query.overview();
    }

    @GetMapping("/compare")
    public ResultDO<WorkbenchDTO.Comparison> compare(@RequestParam("liveQty") int live,
                                                      @RequestParam("shadowQty") int shadow) {
        return query.compare(live, shadow);
    }

    @PutMapping("/rules")
    public ResultDO<Void> revise(@RequestBody ReviseRuleRequestDTO r) {
        return commands.reviseRule(r);
    }

    @PutMapping("/stock")
    public ResultDO<Void> adjust(@RequestBody AdjustStockRequestDTO r) {
        return commands.adjustStock(r);
    }
}
