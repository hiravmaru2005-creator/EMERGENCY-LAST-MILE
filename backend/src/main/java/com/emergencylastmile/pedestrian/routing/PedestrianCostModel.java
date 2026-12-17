package com.emergencylastmile.pedestrian.routing;

import com.emergencylastmile.graph.entity.GraphEdge;
import java.math.BigDecimal;

/**
 * Locked V1 pedestrian edge classification priority and cost constants.
 * Steps take priority over width classification.
 */
public final class PedestrianCostModel {

    public static final double STEPS_SPEED_MPS = 0.45;
    public static final int STEPS_PENALTY_SECONDS = 20;

    public static final double TIGHT_ALLEY_SPEED_MPS = 0.65;
    public static final int TIGHT_ALLEY_PENALTY_SECONDS = 10;

    public static final double STANDARD_LANE_SPEED_MPS = 1.1;
    public static final int STANDARD_LANE_PENALTY_SECONDS = 0;

    public static final BigDecimal STANDARD_LANE_MIN_WIDTH_M = new BigDecimal("1.50");

    public enum Classification {
        STEPS(STEPS_SPEED_MPS, STEPS_PENALTY_SECONDS),
        TIGHT_ALLEY_OR_UNKNOWN_WIDTH(TIGHT_ALLEY_SPEED_MPS, TIGHT_ALLEY_PENALTY_SECONDS),
        STANDARD_LANE(STANDARD_LANE_SPEED_MPS, STANDARD_LANE_PENALTY_SECONDS);

        private final double speedMps;
        private final int obstaclePenaltySeconds;

        Classification(double speedMps, int obstaclePenaltySeconds) {
            this.speedMps = speedMps;
            this.obstaclePenaltySeconds = obstaclePenaltySeconds;
        }

        public double speedMps() {
            return speedMps;
        }

        public int obstaclePenaltySeconds() {
            return obstaclePenaltySeconds;
        }
    }

    private PedestrianCostModel() {
    }

    public static Classification classify(GraphEdge edge) {
        if (Boolean.TRUE.equals(edge.getHasSteps())) {
            return Classification.STEPS;
        }
        BigDecimal widthM = edge.getWidthM();
        if (widthM == null || widthM.compareTo(STANDARD_LANE_MIN_WIDTH_M) < 0) {
            return Classification.TIGHT_ALLEY_OR_UNKNOWN_WIDTH;
        }
        return Classification.STANDARD_LANE;
    }

    public static double estimateTravelTimeSeconds(GraphEdge edge) {
        Classification classification = classify(edge);
        return (edge.getLengthM().doubleValue() / classification.speedMps())
                + classification.obstaclePenaltySeconds();
    }
}
