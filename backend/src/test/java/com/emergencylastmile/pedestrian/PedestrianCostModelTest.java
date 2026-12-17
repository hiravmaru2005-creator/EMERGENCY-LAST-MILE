package com.emergencylastmile.pedestrian;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.emergencylastmile.graph.entity.GraphEdge;
import com.emergencylastmile.pedestrian.routing.PedestrianCostModel;
import com.emergencylastmile.pedestrian.routing.PedestrianCostModel.Classification;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class PedestrianCostModelTest {

    @Test
    void stepsTakePriorityOverWidthAndApplyLockedConstants() {
        GraphEdge wideSteps = edge(new BigDecimal("100.00"), true, new BigDecimal("2.50"));
        assertThat(PedestrianCostModel.classify(wideSteps)).isEqualTo(Classification.STEPS);
        assertThat(Classification.STEPS.speedMps()).isEqualTo(0.45);
        assertThat(Classification.STEPS.obstaclePenaltySeconds()).isEqualTo(20);
        assertThat(PedestrianCostModel.estimateTravelTimeSeconds(wideSteps))
                .isCloseTo((100.0 / 0.45) + 20.0, within(1e-6));
    }

    @Test
    void tightAlleyAndUnknownWidthReceiveConservativeCost() {
        GraphEdge narrow = edge(new BigDecimal("65.00"), false, new BigDecimal("1.20"));
        GraphEdge unknownWidth = edge(new BigDecimal("65.00"), false, null);

        assertThat(PedestrianCostModel.classify(narrow)).isEqualTo(Classification.TIGHT_ALLEY_OR_UNKNOWN_WIDTH);
        assertThat(PedestrianCostModel.classify(unknownWidth)).isEqualTo(Classification.TIGHT_ALLEY_OR_UNKNOWN_WIDTH);
        assertThat(Classification.TIGHT_ALLEY_OR_UNKNOWN_WIDTH.speedMps()).isEqualTo(0.65);
        assertThat(Classification.TIGHT_ALLEY_OR_UNKNOWN_WIDTH.obstaclePenaltySeconds()).isEqualTo(10);
        assertThat(PedestrianCostModel.estimateTravelTimeSeconds(unknownWidth))
                .isCloseTo((65.0 / 0.65) + 10.0, within(1e-6));
    }

    @Test
    void standardLaneAtLeastOnePointFiveMetersUsesStandardSpeedAndZeroPenalty() {
        GraphEdge standard = edge(new BigDecimal("110.00"), false, new BigDecimal("1.50"));

        assertThat(PedestrianCostModel.classify(standard)).isEqualTo(Classification.STANDARD_LANE);
        assertThat(Classification.STANDARD_LANE.speedMps()).isEqualTo(1.1);
        assertThat(Classification.STANDARD_LANE.obstaclePenaltySeconds()).isEqualTo(0);
        assertThat(PedestrianCostModel.estimateTravelTimeSeconds(standard))
                .isCloseTo(100.0, within(1e-6));
    }

    private GraphEdge edge(BigDecimal lengthM, boolean hasSteps, BigDecimal widthM) {
        GraphEdge edge = new GraphEdge();
        edge.setLengthM(lengthM);
        edge.setHasSteps(hasSteps);
        edge.setWidthM(widthM);
        return edge;
    }
}
