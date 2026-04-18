package de.rwth_aachen.phyphox.data;

import androidx.camera.core.ImageProxy;

public class AuditSnapshot {
    public final ImageProxy image;
    public final AccelerometerSample imuData;

    public AuditSnapshot(ImageProxy image, AccelerometerSample imuData) {
        this.image = image;
        this.imuData = imuData;
    }
}
