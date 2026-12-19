package com.stylepulse.domain.capacity.model.result;

import java.util.List;
import java.time.LocalDateTime;

public record SlotScheduleResult(Long factoryId, Long lineId, String date, int total, List<Hold> holds) {
    public record Hold(String id, Long decisionId, String status, int qty, LocalDateTime expireAt) {}
}
