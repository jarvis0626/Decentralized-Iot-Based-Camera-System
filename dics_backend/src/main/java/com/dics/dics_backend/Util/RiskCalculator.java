package com.dics.dics_backend.Util;

public class RiskCalculator {

    public static double computeRisk(int openPorts, int cveCount, Double maxCvss) {
        double score = 0.0;

        // Ports weight (max 40)
        score += Math.min(openPorts * 8.0, 40.0);

        // Count of CVEs weight (max 30)
        score += Math.min(cveCount * 5.0, 30.0);

        // CVSS score weight (max 30)
        if (maxCvss != null) {
            score += (maxCvss / 10.0) * 30.0;
        }

        return Math.min(score, 100.0);
    }

    public static String level(double riskScore) {
        if (riskScore >= 75) return "HIGH";
        if (riskScore >= 45) return "MEDIUM";
        return "LOW";
    }
}