package com.stylepulse.application.replenish.scenario;

import com.stylepulse.application.replenish.assembler.FactoryOrderCommandAssembler;
import com.stylepulse.application.replenish.port.FactoryOrderCommand;
import com.stylepulse.application.replenish.port.FactoryOrderPort;
import com.stylepulse.common.result.ResultDO;
import com.stylepulse.domain.replenish.model.result.DispatchMessageResult;
import com.stylepulse.domain.replenish.model.result.ReplenishDecisionResult;
import com.stylepulse.domain.replenish.repository.DispatchMessageRepository;
import com.stylepulse.domain.replenish.service.ReplenishDomainService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.regex.Pattern;

/**
 * 生产指令补投服务（本地消息表的消费端）。
 *
 * <p>它回答一个必须回答的问题：<b>如果调用工厂时超时了，但我们并不知道对方到底收没收到，怎么办？</b>
 * 答案是"重试 + 幂等"，而幂等由工厂侧按 decisionId 去重保证（本工程里用日志模拟）。</p>
 *
 * <p>这套机制存在的意义：决策单已经落库、产能已经预占，如果因为一次网络抖动就丢单，
 * 运营第二天才会发现——那时追单窗口已经过了。</p>
 */
@Service
public class ReplenishDispatchAppServiceImpl {

    private static final Logger log = LoggerFactory.getLogger(ReplenishDispatchAppServiceImpl.class);

    private static final Pattern BIZ_DATE = Pattern.compile(";bizDate=([0-9]{4}-[0-9]{2}-[0-9]{2});totalQty=");

    /** 单次补投上限，避免一个坏掉的工厂拖垮整个任务 */
    private static final int BATCH_SIZE = 50;

    /** 失败后的重试间隔（秒）。真实项目应做指数退避 */
    private static final int RETRY_DELAY_SECONDS = 60;

    private final DispatchMessageRepository dispatchMessageRepository;
    private final ReplenishDomainService replenishDomainService;
    private final FactoryOrderCommandAssembler commandAssembler;
    private final FactoryOrderPort factoryOrderPort;

    public ReplenishDispatchAppServiceImpl(DispatchMessageRepository dispatchMessageRepository,
                                           ReplenishDomainService replenishDomainService,
                                           FactoryOrderCommandAssembler commandAssembler,
                                           FactoryOrderPort factoryOrderPort) {
        this.dispatchMessageRepository = dispatchMessageRepository;
        this.replenishDomainService = replenishDomainService;
        this.commandAssembler = commandAssembler;
        this.factoryOrderPort = factoryOrderPort;
    }

    /** 首次投递和补投共用。SENT 后只重试本地状态，绝不提前 ACK。 */
    ResultDO<Void> dispatch(String msgId, FactoryOrderCommand command) {
        ResultDO<Void> sent = factoryOrderPort.dispatch(command);
        if (!sent.isSuccess()) {
            return ResultDO.buildFailResult("DISPATCH_FAILED", "工厂下发失败，已保留产能等待重试");
        }
        ResultDO<Void> recorded = dispatchMessageRepository.markSent(msgId);
        if (!recorded.isSuccess()) {
            return recorded;
        }
        return finishDispatch(msgId, command.getDecisionId());
    }

    private ResultDO<Void> finishDispatch(String msgId, Long decisionId) {
        ResultDO<Void> marked = replenishDomainService.markDispatched(decisionId);
        if (!marked.isSuccess()) {
            return marked;
        }
        return dispatchMessageRepository.markAck(msgId);
    }

    private ResultDO<Void> retry(DispatchMessageResult message) {
        ResultDO<ReplenishDecisionResult> result = replenishDomainService.queryDecision(message.getDecisionId());
        if (!result.isSuccess() || result.getData() == null) {
            return ResultDO.buildFailResult("DECISION_READ_FAILED", "无法读取待补投决策");
        }
        ReplenishDecisionResult decision = result.getData();
        if (!"APPROVED".equals(decision.getStatus())) {
            // 已下发或已结束的决策不再向工厂投递。
            return dispatchMessageRepository.markAck(message.getMsgId());
        }
        if (message.isSent()) {
            return finishDispatch(message.getMsgId(), message.getDecisionId());
        }
        // 跨日重试仍使用原来锁定的产能日期。
        var date = BIZ_DATE.matcher(message.getPayload());
        if (!date.find()) {
            return ResultDO.buildFailResult("INVALID_MESSAGE", "补投消息缺少排产日");
        }
        FactoryOrderCommand command = commandAssembler.build(decision);
        command.setBizDate(date.group(1));
        return dispatch(message.getMsgId(), command);
    }

    /**
     * 补投一批待发消息。
     *
     * @return 本批成功条数，便于监控
     */
    public int retryPending() {
        ResultDO<List<DispatchMessageResult>> pendingResult =
                dispatchMessageRepository.queryPending(BATCH_SIZE);
        if (!pendingResult.isSuccess() || pendingResult.getData() == null || pendingResult.getData().isEmpty()) {
            return 0;
        }

        int success = 0;
        for (DispatchMessageResult message : pendingResult.getData()) {
            try {
                ResultDO<Void> result = retry(message);
                if (result.isSuccess()) {
                    success++;
                    continue;
                }
                log.warn("补投失败, msgId={}, msg={}", message.getMsgId(), result.getMsg());
            } catch (RuntimeException e) {
                log.error("补偿投递异常, msgId={}", message.getMsgId(), e);
            }
            ResultDO<Void> delayed = dispatchMessageRepository.markFailed(message.getMsgId(), RETRY_DELAY_SECONDS);
            if (!delayed.isSuccess()) {
                log.error("设置补投时间失败, msgId={}, msg={}", message.getMsgId(), delayed.getMsg());
            }
        }
        if (success > 0) {
            log.info("本地消息补投完成，成功 {} 条", success);
        }
        return success;
    }
}
