package de.rwth_aachen.phyphox.data;

public class AuditorDataBridge {
    private static AuditorDataBridge instance;
    private final CircularBuffer accelerometerBuffer;
    
    private AuditorDataBridge() {
        // Default capacity set to 1000
        accelerometerBuffer = new CircularBuffer(1000);
    }
    
    public static synchronized AuditorDataBridge getInstance() {
        if (instance == null) {
            instance = new AuditorDataBridge();
        }
        return instance;
    }
    
    public void addAccelerometerSample(float x, float y, float z, long nanoTime) {
        accelerometerBuffer.add(new AccelerometerSample(x, y, z, nanoTime));
    }
    
    public CircularBuffer getAccelerometerBuffer() {
        return accelerometerBuffer;
    }
}
