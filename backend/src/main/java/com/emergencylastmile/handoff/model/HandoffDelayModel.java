package com.emergencylastmile.handoff.model;

/**
 * Locked V1 handoff delay constants and calculation:
 * T_handoff = 90 + (high_congestion ? 30 : 0).
 */
public final class HandoffDelayModel {

    public static final int BASE_HANDOFF_SECONDS = 90;
    public static final int HIGH_CONGESTION_PENALTY_SECONDS = 30;

    private HandoffDelayModel() {
    }

    public static int calculateHandoffDelaySeconds(boolean highCongestion) {
        return BASE_HANDOFF_SECONDS + (highCongestion ? HIGH_CONGESTION_PENALTY_SECONDS : 0);
    }
}
