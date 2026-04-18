package de.rwth_aachen.phyphox.data;

public class CircularBuffer {
    private final AccelerometerSample[] buffer;
    private int head = 0;
    private int tail = 0;
    private int count = 0;
    private final int capacity;

    public CircularBuffer(int capacity) {
        this.capacity = capacity;
        this.buffer = new AccelerometerSample[capacity];
    }

    public synchronized void add(AccelerometerSample sample) {
        buffer[tail] = sample;
        tail = (tail + 1) % capacity;
        if (count < capacity) {
            count++;
        } else {
            head = (head + 1) % capacity; // overwrite oldest
        }
    }

    public synchronized AccelerometerSample[] getSnapshot() {
        AccelerometerSample[] snapshot = new AccelerometerSample[count];
        for (int i = 0; i < count; i++) {
            snapshot[i] = buffer[(head + i) % capacity];
        }
        return snapshot;
    }

    public synchronized AccelerometerSample getNearestSample(long targetTimestamp) {
        if (count == 0) return null;

        AccelerometerSample nearest = null;
        long minDiff = Long.MAX_VALUE;

        for (int i = 0; i < count; i++) {
            AccelerometerSample sample = buffer[(head + i) % capacity];
            long diff = Math.abs(sample.timestamp - targetTimestamp);
            if (diff < minDiff) {
                minDiff = diff;
                nearest = sample;
            }
        }
        return nearest;
    }

    public synchronized int getCount() {
        return count;
    }

    public int getCapacity() {
        return capacity;
    }
}
