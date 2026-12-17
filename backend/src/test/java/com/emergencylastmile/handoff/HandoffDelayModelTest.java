package com.emergencylastmile.handoff;

import static org.assertj.core.api.Assertions.assertThat;

import com.emergencylastmile.handoff.model.HandoffDelayModel;
import org.junit.jupiter.api.Test;

class HandoffDelayModelTest {

    @Test
    void handoffDelayMatchesLockedBaseAndHighCongestionConstants() {
        assertThat(HandoffDelayModel.BASE_HANDOFF_SECONDS).isEqualTo(90);
        assertThat(HandoffDelayModel.HIGH_CONGESTION_PENALTY_SECONDS).isEqualTo(30);
        assertThat(HandoffDelayModel.calculateHandoffDelaySeconds(false)).isEqualTo(90);
        assertThat(HandoffDelayModel.calculateHandoffDelaySeconds(true)).isEqualTo(120);
    }
}
