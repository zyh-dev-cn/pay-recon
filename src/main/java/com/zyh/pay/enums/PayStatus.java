package com.zyh.pay.enums;

import java.util.Map;
import java.util.Set;

/**
 * 支付单状态机。
 * 所有合法迁移集中定义在 TRANSITIONS 中，是唯一事实来源。
 */
public enum PayStatus {

    INIT,
    PAYING,
    SUCCESS,
    FAILED,
    CLOSED;

    private static final Map<PayStatus, Set<PayStatus>> TRANSITIONS = Map.of(
            INIT, Set.of(PAYING, CLOSED),
            PAYING, Set.of(SUCCESS, FAILED, CLOSED),
            SUCCESS, Set.of(),
            FAILED, Set.of(),
            CLOSED, Set.of()
    );

    public boolean canTransitionTo(PayStatus target) {
        return TRANSITIONS.getOrDefault(this, Set.of()).contains(target);
    }

    public boolean isFinal() {
        return TRANSITIONS.getOrDefault(this, Set.of()).isEmpty();
    }
}
