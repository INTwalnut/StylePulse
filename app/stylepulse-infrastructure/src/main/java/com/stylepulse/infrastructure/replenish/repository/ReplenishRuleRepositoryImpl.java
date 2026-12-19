package com.stylepulse.infrastructure.replenish.repository;

import com.stylepulse.domain.replenish.model.param.RuleRevisionParam;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.stylepulse.common.result.ResultDO;
import com.stylepulse.domain.replenish.model.aggregate.ReplenishRuleAggregate;
import com.stylepulse.domain.replenish.model.param.MatchStyleParam;
import com.stylepulse.domain.replenish.repository.ReplenishRuleRepository;
import com.stylepulse.infrastructure.replenish.converter.ReplenishRuleConverter;
import com.stylepulse.infrastructure.replenish.index.ReplenishRuleIndex;
import com.stylepulse.infrastructure.replenish.mysql.mapper.ReplenishRuleMapper;
import com.stylepulse.infrastructure.replenish.mysql.po.ReplenishRulePO;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 返单规则仓储实现 —— 倒排索引的持有者。
 *
 * <p>索引放在 {@code volatile} 字段里，刷新时整体替换引用（双缓冲）：
 * 构建新索引期间，读请求继续用旧索引，不会出现"索引正在重建、查询返回空"的抖动。
 * 这正是"规则热更新不影响线上"的实现方式。</p>
 */
@Component
public class ReplenishRuleRepositoryImpl implements ReplenishRuleRepository {

    private static final Logger log = LoggerFactory.getLogger(ReplenishRuleRepositoryImpl.class);

    private final ReplenishRuleMapper replenishRuleMapper;

    /** 当前生效的索引；volatile 保证刷新后其他线程立即可见 */
    private volatile ReplenishRuleIndex index = ReplenishRuleIndex.empty();

    public ReplenishRuleRepositoryImpl(ReplenishRuleMapper replenishRuleMapper) {
        this.replenishRuleMapper = replenishRuleMapper;
    }

    @PostConstruct
    public void init() {
        refresh();
    }

    /**
     * 重建索引。
     *
     * <p>失败时保留旧索引继续服务——这是"规则改坏了不该让系统停摆"的具体体现。</p>
     */
    public synchronized void refresh() {
        try {
            ResultDO<List<ReplenishRuleAggregate>> all = queryAllEnabled();
            if (!all.isSuccess()) {
                log.warn("规则索引重建失败，保留旧索引: {}", all.getMsg());
                return;
            }
            ReplenishRuleIndex newIndex = ReplenishRuleIndex.build(all.getData());
            this.index = newIndex;
            log.info("规则索引重建完成，规则数={}", newIndex.size());
        } catch (Throwable e) {
            log.error("规则索引重建异常，保留旧索引", e);
        }
    }

    @Override
    public ResultDO<List<ReplenishRuleAggregate>> queryMatchedRules(MatchStyleParam param) {
        try {
            // 第一段：位图交集粗筛（可能多召回）
            List<ReplenishRuleAggregate> candidates = index.candidates(param);
            if (candidates.isEmpty()) {
                return ResultDO.buildSuccessResult(new ArrayList<>());
            }
            // 第二段：精确判断，剔除桶化带来的误召回
            List<ReplenishRuleAggregate> matched = new ArrayList<>();
            for (ReplenishRuleAggregate rule : candidates) {
                if (rule.matchStyle(param)) {
                    matched.add(rule);
                }
            }
            log.debug("规则命中: 候选={}, 精确命中={}", candidates.size(), matched.size());
            return ResultDO.buildSuccessResult(matched);
        } catch (Throwable e) {
            log.error("规则匹配异常, param={}", param, e);
            return ResultDO.buildFailResult("SYSTEM_ERROR", "规则匹配失败");
        }
    }

    @Override
    public ResultDO<List<ReplenishRuleAggregate>> queryAllEnabled() {
        try {
            List<ReplenishRulePO> pos = replenishRuleMapper.selectList(
                    new LambdaQueryWrapper<ReplenishRulePO>()
                            .eq(ReplenishRulePO::getEnabled, 1)
                            .orderByDesc(ReplenishRulePO::getPriority));
            List<ReplenishRuleAggregate> rules = new ArrayList<>(pos.size());
            for (ReplenishRulePO po : pos) {
                rules.add(ReplenishRuleConverter.toAggregate(po));
            }
            return ResultDO.buildSuccessResult(rules);
        } catch (Throwable e) {
            log.error("查询规则异常", e);
            return ResultDO.buildFailResult("SYSTEM_ERROR", "查询规则失败");
        }
    }

    @Override
    public ResultDO<List<ReplenishRuleAggregate>> queryAll() {
        try {
            var rows = replenishRuleMapper.selectList(new LambdaQueryWrapper<ReplenishRulePO>()
                    .orderByDesc(ReplenishRulePO::getPriority).orderByAsc(ReplenishRulePO::getId));
            return ResultDO.buildSuccessResult(rows.stream().map(ReplenishRuleConverter::toAggregate).toList());
        } catch (RuntimeException e) {
            log.error("读取规则配置失败", e);
            return ResultDO.buildFailResult("RULE_READ_FAILED", "无法读取规则");
        }
    }

    /** 单实例演示项目。先建候选索引，CAS 成功才发布，避免使用可变的旧索引对象。 */
    @Override
    public synchronized ResultDO<Void> revise(RuleRevisionParam p) {
        try {
            var rows = replenishRuleMapper.selectList(new LambdaQueryWrapper<ReplenishRulePO>());
            var rule = rows.stream().filter(r -> r.getId().equals(p.id())).findFirst().orElse(null);
            if (rule == null) return ResultDO.buildFailResult("RULE_NOT_FOUND", "规则不存在");
            if (rule.getRuleVersion() != p.version()) return conflict();
            rule.setEnabled(p.enabled() ? 1 : 0);
            rule.setPriority(p.priority());
            rule.setCycleFactor(p.cycle());
            rule.setGrowthFactor(p.growth());
            rule.setMoq(p.moq());
            rule.setMaxMultiplier(p.cap());
            rule.setRuleVersion(p.version() + 1);
            var next = ReplenishRuleIndex.build(rows.stream().map(ReplenishRuleConverter::toAggregate).toList());
            int affected = replenishRuleMapper.update(rule, new LambdaUpdateWrapper<ReplenishRulePO>()
                    .eq(ReplenishRulePO::getId, p.id()).eq(ReplenishRulePO::getRuleVersion, p.version()));
            if (affected != 1) return conflict();
            index = next;
            return ResultDO.buildSuccessResult();
        } catch (RuntimeException e) {
            log.error("发布规则失败", e);
            return ResultDO.buildFailResult("RULE_SAVE_FAILED", "发布规则失败");
        }
    }

    private ResultDO<Void> conflict() {
        return ResultDO.buildFailResult("VERSION_CONFLICT", "规则已被其他人修改，请刷新后再试");
    }
}
