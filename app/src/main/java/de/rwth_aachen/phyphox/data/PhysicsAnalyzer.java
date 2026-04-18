package de.rwth_aachen.phyphox.data;

import android.util.Log;
import de.rwth_aachen.phyphox.Analysis;

public class PhysicsAnalyzer {

    private static final String TAG = "PhysicsAnalyzer";

    public static StructuralAuditResult analyze(AccelerometerSample[] samples) {
        if (samples == null || samples.length < 2) {
            return null;
        }

        int n = samples.length;

        // Calculate dynamic sampling rate
        long durationNanos = samples[n - 1].timestamp - samples[0].timestamp;
        if (durationNanos <= 0) return null;

        double durationSeconds = durationNanos / 1e9;
        double sampleRate = n / durationSeconds;

        Analysis.FFT fft = new Analysis.FFT();
        fft.prepare(n);

        Double[] x = new Double[fft.np2];
        Double[] y = new Double[fft.np2];

        // 1. Calculate the dynamic magnitude of the acceleration vector
        Double[] timeDomainMag = new Double[n];
        for (int i = 0; i < fft.np2; i++) {
            if (i < n) {
                double sx = samples[i].x;
                double sy = samples[i].y;
                double sz = samples[i].z;
                
                // M = sqrt(x^2 + y^2 + z^2) - g
                double mag = Math.sqrt(sx * sx + sy * sy + sz * sz) - 9.81;
                timeDomainMag[i] = Math.abs(mag);
                x[i] = mag;
            } else {
                x[i] = 0.0;
            }
            y[i] = 0.0;
        }

        // 2. Perform FFT
        fft.calculate(x, y);

        // 3. Find dominant frequency (ignoring DC at i=0)
        double maxMag = -1;
        int maxIndex = -1;
        for (int i = 1; i < fft.np2 / 2; i++) {
            double mag = Math.sqrt(x[i] * x[i] + y[i] * y[i]);
            if (mag > maxMag) {
                maxMag = mag;
                maxIndex = i;
            }
        }

        double dominantFrequency = maxIndex * (sampleRate / fft.np2);

        // 4. Logarithmic Decrement Calculation
        double dampingRatio = 0.0;
        if (dominantFrequency > 0) {
            // Find global maximum peak (x0)
            double x0 = -1;
            int x0Index = -1;
            for (int i = 0; i < n; i++) {
                if (timeDomainMag[i] > x0) {
                    x0 = timeDomainMag[i];
                    x0Index = i;
                }
            }

            // Define target number of cycles (n = 5)
            int targetCycles = 5;
            double periodSeconds = 1.0 / dominantFrequency;
            double targetTimeOffset = targetCycles * periodSeconds;

            // Convert time offset to array index offset
            int indexOffset = (int) (targetTimeOffset * sampleRate);
            int targetIndex = x0Index + indexOffset;

            // Search for local peak x_n around the target offset
            if (targetIndex < n) {
                int searchRadius = (int) (0.2 * periodSeconds * sampleRate); // 20% of a period window
                int searchStart = Math.max(x0Index + 1, targetIndex - searchRadius);
                int searchEnd = Math.min(n - 1, targetIndex + searchRadius);

                double x_n = -1;
                for (int i = searchStart; i <= searchEnd; i++) {
                    if (timeDomainMag[i] > x_n) {
                        x_n = timeDomainMag[i];
                    }
                }

                // Apply Logarithmic Decrement formula
                if (x_n > 0 && x0 > x_n) {
                    double delta = (1.0 / targetCycles) * Math.log(x0 / x_n);
                    dampingRatio = delta / Math.sqrt(4 * Math.PI * Math.PI + delta * delta);
                }
            }
        }

        // 5. Calculate efficiency score
        // e.g. Mapping 0 damping to 100% efficiency. 
        double efficiencyScore = Math.max(0, 100 * (1.0 - dampingRatio));
        
        // 6. Fatigue Flag
        boolean hasFatigueFlag = dampingRatio > 0.05;

        Log.d(TAG, "Structural Audit complete. Freq: " + dominantFrequency + 
                   "Hz, Damping: " + dampingRatio + 
                   ", Efficiency: " + efficiencyScore + 
                   ", Fatigue: " + hasFatigueFlag);

        return new StructuralAuditResult(dominantFrequency, dampingRatio, efficiencyScore, hasFatigueFlag);
    }
}
