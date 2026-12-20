package com.stylepulse.start;

import com.stylepulse.application.replenish.port.FactoryOrderPort;
import com.stylepulse.application.replenish.scenario.ReplenishDispatchAppServiceImpl;
import com.stylepulse.client.replenish.ReplenishDecisionAppService;
import com.stylepulse.client.replenish.req.ApproveDecisionRequestDTO;
import com.stylepulse.common.result.ResultDO;
import com.stylepulse.domain.capacity.model.result.ReserveCapacityResult;
import com.stylepulse.domain.capacity.service.CapacityDomainService;
import com.stylepulse.domain.replenish.model.result.ReplenishDecisionResult;
import com.stylepulse.domain.replenish.service.ReplenishDomainService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:dispatch;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE")
class DispatchFailureTest {
    @Autowired ReplenishDecisionAppService approvals;
    @Autowired ReplenishDispatchAppServiceImpl retries;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean CapacityDomainService capacity;
    @MockitoBean ReplenishDomainService decisions;
    @MockitoBean FactoryOrderPort factory;
    private final ApproveDecisionRequestDTO request = new ApproveDecisionRequestDTO();

    @BeforeEach
    void prepare() {
        jdbc.update("DELETE FROM t_local_message");
        request.setDecisionId(22L);
        request.setApproved(true);
        var decision = new ReplenishDecisionResult();
        decision.setDecisionId(22L);
        decision.setStyleId(1L);
        decision.setTotalQty(100);
        decision.setStatus("APPROVED");
        when(decisions.approveDecision(any())).thenReturn(ResultDO.buildSuccessResult(decision));
        when(decisions.queryDecision(22L)).thenReturn(ResultDO.buildSuccessResult(decision));
        when(capacity.reserve(any())).thenReturn(ResultDO.buildSuccessResult(ReserveCapacityResult.ok("hold", 700)));
        when(capacity.confirm(any())).thenReturn(ResultDO.buildSuccessResult());
    }

    @Test
    void failedConfirmationRollsBackMessageAndNeverDispatches() {
        when(capacity.confirm(any())).thenReturn(ResultDO.buildFailResult("HOLD_EXPIRED", "已过期"));
        when(capacity.release("hold")).thenReturn(ResultDO.buildSuccessResult());
        when(decisions.markPendingCapacity(22L)).thenReturn(ResultDO.buildSuccessResult());
        assertThat(approvals.approveDecision(request).getCode()).isEqualTo("HOLD_EXPIRED");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM t_local_message", Integer.class)).isZero();
        verify(capacity).release("hold");
        verify(decisions).markPendingCapacity(22L);
        verify(decisions, never()).markDispatched(any());
        verifyNoInteractions(factory);
    }

    @Test
    void failedDecisionWriteRetriesOnlyLocalState() {
        when(factory.dispatch(any())).thenReturn(ResultDO.buildSuccessResult());
        when(decisions.markDispatched(22L)).thenReturn(ResultDO.buildFailResult("LOCK_FAIL", "忙"))
                .thenReturn(ResultDO.buildSuccessResult());
        assertThat(approvals.approveDecision(request).getCode()).isEqualTo("LOCK_FAIL");
        assertThat(status()).isEqualTo("SENT");
        retryNow();
        verify(factory, times(1)).dispatch(any());
        verify(decisions, times(2)).markDispatched(22L);
    }

    @Test
    void factoryTimeoutRetainsConfirmedCapacityForRetry() {
        when(factory.dispatch(any())).thenReturn(ResultDO.buildFailResult("TIMEOUT", "超时"))
                .thenReturn(ResultDO.buildSuccessResult());
        when(decisions.markDispatched(22L)).thenReturn(ResultDO.buildSuccessResult());
        assertThat(approvals.approveDecision(request).isSuccess()).isFalse();
        assertThat(status()).isEqualTo("INIT");
        retryNow();
        verify(capacity).confirm(any());
        verify(capacity, never()).release(any());
        verify(factory, times(2)).dispatch(any());
    }

    private void retryNow() {
        jdbc.update("UPDATE t_local_message SET next_retry_at = DATEADD('MINUTE', -1, CURRENT_TIMESTAMP)");
        assertThat(retries.retryPending()).isOne();
        assertThat(status()).isEqualTo("ACK");
    }

    private String status() {
        return jdbc.queryForObject("SELECT status FROM t_local_message", String.class);
    }
}
