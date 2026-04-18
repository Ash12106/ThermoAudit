package de.rwth_aachen.phyphox.camera.analyzer;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;

import de.rwth_aachen.phyphox.data.AccelerometerSample;
import de.rwth_aachen.phyphox.data.AuditorDataBridge;
import de.rwth_aachen.phyphox.data.AuditSnapshot;

public class VisionAnalyzer implements ImageAnalysis.Analyzer {

    private static final String TAG = "VisionAnalyzer";

    // Callback interface to pass the snapshot out before closing the frame
    public interface SnapshotListener {
        void onSnapshotReady(AuditSnapshot snapshot);
    }

    private SnapshotListener listener;

    public VisionAnalyzer() {
        this.listener = null;
    }

    public VisionAnalyzer(SnapshotListener listener) {
        this.listener = listener;
    }

    @Override
    public void analyze(@NonNull ImageProxy image) {
        long imageTimestamp = image.getImageInfo().getTimestamp();

        // Retrieve the most temporally synchronized IMU sample from the buffer
        AccelerometerSample nearestSample = AuditorDataBridge.getInstance()
                .getAccelerometerBuffer()
                .getNearestSample(imageTimestamp);

        if (nearestSample != null) {
            AuditSnapshot snapshot = new AuditSnapshot(image, nearestSample);
            
            // Pass to the listener for immediate processing if available
            if (listener != null) {
                listener.onSnapshotReady(snapshot);
            } else {
                Log.d(TAG, "Created AuditSnapshot. Image ts: " + imageTimestamp + " IMU ts: " + nearestSample.timestamp);
            }
        } else {
            Log.w(TAG, "No IMU data found in AuditorDataBridge for current frame.");
        }

        // Extremely important: Close the ImageProxy to unblock CameraX and maintain highest possible FPS
        image.close();
    }
}
