package de.rwth_aachen.phyphox.data;

public class StructuralAuditResult {
    public final double dominantFrequency;
    public final double dampingRatio;
    public final double efficiencyScore;
    public final boolean hasFatigueFlag;

    public StructuralAuditResult(double dominantFrequency, double dampingRatio, double efficiencyScore, boolean hasFatigueFlag) {
        this.dominantFrequency = dominantFrequency;
        this.dampingRatio = dampingRatio;
        this.efficiencyScore = efficiencyScore;
        this.hasFatigueFlag = hasFatigueFlag;
    }
}
