package de.rwth_aachen.phyphox.data;

import android.media.Image;
import android.util.Log;

import androidx.camera.core.ImageProxy;

import org.opencv.core.Core;
import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.core.MatOfByte;
import org.opencv.core.MatOfFloat;
import org.opencv.core.MatOfPoint;
import org.opencv.core.MatOfPoint2f;
import org.opencv.core.Point;
import org.opencv.core.TermCriteria;
import org.opencv.imgproc.Imgproc;
import org.opencv.video.Video;

import java.nio.ByteBuffer;

import android.graphics.PointF;
import java.util.ArrayList;
import java.util.List;

public class StrainAnalyzer {

    private static final String TAG = "StrainAnalyzer";
    private static boolean isOpenCVLoaded = false;

    // We can manually load the library if OpenCVLoader.initDebug() is not used
    static {
        try {
            System.loadLibrary("opencv_java4"); // Or opencv_java3 depending on the version
            isOpenCVLoaded = true;
        } catch (UnsatisfiedLinkError e) {
            Log.e(TAG, "OpenCV native library failed to load.", e);
        }
    }

    public static class StrainResult {
        public final double averageDisplacement;
        public final double phaseShift;
        public final boolean highEnergyLoss;
        public final List<PointF> highDisplacementPoints;

        public StrainResult(double averageDisplacement, double phaseShift, boolean highEnergyLoss, List<PointF> highDisplacementPoints) {
            this.averageDisplacement = averageDisplacement;
            this.phaseShift = phaseShift;
            this.highEnergyLoss = highEnergyLoss;
            this.highDisplacementPoints = highDisplacementPoints;
        }
    }

    public static StrainResult analyzeSurfaceStrain(AuditSnapshot previous, AuditSnapshot current) {
        if (!isOpenCVLoaded || previous == null || current == null) {
            return null;
        }

        // Convert Y-plane of ImageProxy to OpenCV Grayscale Mat
        Mat prevGray = imageProxyToGrayMat(previous.image);
        Mat currGray = imageProxyToGrayMat(current.image);

        if (prevGray == null || currGray == null) {
            return null;
        }

        // 1. Generate grid of points to track in the previous frame
        MatOfPoint2f prevPoints = new MatOfPoint2f();
        
        // We can either use goodFeaturesToTrack or a uniform grid. Using goodFeaturesToTrack for better tracking:
        MatOfPoint tempFeatures = new MatOfPoint();
        Imgproc.goodFeaturesToTrack(prevGray, tempFeatures, 100, 0.3, 7);
        prevPoints.fromArray(tempFeatures.toArray());

        if (prevPoints.empty()) {
            prevGray.release();
            currGray.release();
            return null;
        }

        // 2. Lucas-Kanade Optical Flow
        MatOfPoint2f currPoints = new MatOfPoint2f();
        MatOfByte status = new MatOfByte();
        MatOfFloat err = new MatOfFloat();
        
        TermCriteria criteria = new TermCriteria(TermCriteria.COUNT + TermCriteria.EPS, 10, 0.03);
        
        Video.calcOpticalFlowPyrLK(prevGray, currGray, prevPoints, currPoints, status, err, new org.opencv.core.Size(15, 15), 2, criteria);

        // 3. Calculate average displacement
        Point[] prevArr = prevPoints.toArray();
        Point[] currArr = currPoints.toArray();
        byte[] statusArr = status.toArray();

        double totalDisplacement = 0;
        int validPoints = 0;
        List<PointF> highDisplacementPoints = new ArrayList<>();

        for (int i = 0; i < statusArr.length; i++) {
            if (statusArr[i] == 1) { // Successfully tracked
                double dx = currArr[i].x - prevArr[i].x;
                double dy = currArr[i].y - prevArr[i].y;
                double dist = Math.sqrt(dx * dx + dy * dy);
                totalDisplacement += dist;
                validPoints++;
                
                // If this specific point moved a lot, flag it for the UI overlay
                if (dist > 5.0) { // arbitrary threshold for "high" displacement per frame
                    highDisplacementPoints.add(new PointF((float) currArr[i].x, (float) currArr[i].y));
                }
            }
        }

        double averageDisplacement = validPoints > 0 ? totalDisplacement / validPoints : 0;

        // 4. Calculate Phase Shift
        // The phase shift represents the internal energy loss.
        // For a true phase shift, we would compare the FFT phase of the visual displacement
        // with the FFT phase of the accelerometer data. 
        // Since we are comparing two instantaneous snapshots here, we approximate the "Phase Shift" 
        // as the discrepancy between the expected kinematic movement and the visual movement.
        
        double accelMagPrev = Math.sqrt(previous.imuData.x * previous.imuData.x + previous.imuData.y * previous.imuData.y + previous.imuData.z * previous.imuData.z) - 9.81;
        double accelMagCurr = Math.sqrt(current.imuData.x * current.imuData.x + current.imuData.y * current.imuData.y + current.imuData.z * current.imuData.z) - 9.81;
        
        double accelDelta = Math.abs(accelMagCurr - accelMagPrev);
        
        // Pseudo-phase shift: ratio of non-rigid visual displacement compared to rigid kinetic acceleration
        // (A more rigorous approach would accumulate this over a time-window buffer).
        double phaseShift = 0.0;
        if (accelDelta > 0.01) {
            phaseShift = averageDisplacement / accelDelta; 
        }

        boolean highEnergyLoss = phaseShift > 5.0; // Arbitrary threshold for material fatigue/damping

        Log.d(TAG, "Strain Analysis - Displacement: " + averageDisplacement + ", Phase Shift: " + phaseShift + ", High Loss: " + highEnergyLoss);

        // Memory Management
        prevGray.release();
        currGray.release();
        prevPoints.release();
        currPoints.release();
        status.release();
        err.release();

        return new StrainResult(averageDisplacement, phaseShift, highEnergyLoss, highDisplacementPoints);
    }

    /**
     * Extracts the Luminance (Y) plane from a YUV_420_888 ImageProxy into an OpenCV CV_8UC1 Mat.
     */
    private static Mat imageProxyToGrayMat(ImageProxy image) {
        if (image.getFormat() != android.graphics.ImageFormat.YUV_420_888) {
            Log.e(TAG, "Expected YUV_420_888 image format.");
            return null;
        }

        ImageProxy.PlaneProxy yPlane = image.getPlanes()[0];
        ByteBuffer yBuffer = yPlane.getBuffer();
        
        int width = image.getWidth();
        int height = image.getHeight();
        int rowStride = yPlane.getRowStride();
        
        // If rowStride == width, the buffer is continuous and can be used directly
        byte[] yBytes = new byte[yBuffer.remaining()];
        yBuffer.get(yBytes);
        
        Mat grayMat = new Mat(height, width, CvType.CV_8UC1);
        
        if (rowStride == width) {
            grayMat.put(0, 0, yBytes);
        } else {
            // Unpack non-continuous buffer
            byte[] rowBytes = new byte[width];
            for (int r = 0; r < height; r++) {
                System.arraycopy(yBytes, r * rowStride, rowBytes, 0, width);
                grayMat.put(r, 0, rowBytes);
            }
        }
        
        return grayMat;
    }
}
