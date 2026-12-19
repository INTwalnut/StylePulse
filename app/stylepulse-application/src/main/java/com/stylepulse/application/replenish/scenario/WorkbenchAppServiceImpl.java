package com.stylepulse.application.replenish.scenario;

import com.stylepulse.client.replenish.WorkbenchAppService;
import com.stylepulse.client.replenish.req.ReviseRuleRequestDTO;
import com.stylepulse.client.style.req.AdjustStockRequestDTO;
import com.stylepulse.common.exception.AggregateException;
import com.stylepulse.common.result.ResultDO;
import com.stylepulse.domain.replenish.model.param.RuleRevisionParam;
import com.stylepulse.domain.replenish.repository.ReplenishRuleRepository;
import com.stylepulse.domain.style.model.param.StyleQuery;
import com.stylepulse.domain.style.repository.StyleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

@Service
public class WorkbenchAppServiceImpl implements WorkbenchAppService {
    private final ReplenishRuleRepository rules;
    private final StyleRepository styles;

    public WorkbenchAppServiceImpl(ReplenishRuleRepository rules, StyleRepository styles) {
        this.rules = rules;
        this.styles = styles;
    }

    @Override
    public ResultDO<Void> reviseRule(ReviseRuleRequestDTO r) {
        var check = r.check();
        if (!check.isSuccess()) return check;
        return rules.revise(new RuleRevisionParam(r.id(), r.version(), r.enabled(), r.priority(),
                r.cycle(), r.growth(), r.moq(), r.cap()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ResultDO<Void> adjustStock(AdjustStockRequestDTO r) {
        var check = r.check();
        if (!check.isSuccess()) return check;
        var loaded = styles.query(StyleQuery.byId(r.styleId()));
        if (!loaded.isSuccess()) return ResultDO.buildFailResult(loaded.getCode(), loaded.getMsg());
        var style = loaded.getData();
        if (style == null) return ResultDO.buildFailResult("STYLE_NOT_FOUND", "款式不存在");
        if (!r.version().equals(style.getVersion())) {
            return ResultDO.buildFailResult("VERSION_CONFLICT", "款式已变化，请刷新后重新编辑");
        }
        try {
            style.adjustStock(r.stocks());
            var saved = styles.save(style);
            if (!saved.isSuccess()) TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            return saved;
        } catch (AggregateException e) {
            return ResultDO.buildFailResult(e.getCode(), e.getMessage());
        }
    }
}
