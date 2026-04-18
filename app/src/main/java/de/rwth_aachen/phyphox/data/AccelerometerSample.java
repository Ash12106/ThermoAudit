package de.rwth_aachen.phyphox.data;

public class AccelerometerSample {
    public final float x;
    public final float y;
    public final float z;
    public final long timestamp;

    public AccelerometerSample(float x, float y, float z, long timestamp) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.timestamp = timestamp;
    }
}
