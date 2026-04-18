package de.rwth_aachen.phyphox.ui.auditor

import android.graphics.PointF
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.rwth_aachen.phyphox.data.AccelerometerSample
import de.rwth_aachen.phyphox.data.AuditorDataBridge
import de.rwth_aachen.phyphox.data.PhysicsAnalyzer
import de.rwth_aachen.phyphox.data.StrainAnalyzer
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class AuditorUiState(
    val zAxisHistory: List<Float> = emptyList(),
    val structuralHealthScore: Float = 100f,
    val highDisplacementPoints: List<PointF> = emptyList()
)

class AuditorViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(AuditorUiState())
    val uiState: StateFlow<AuditorUiState> = _uiState.asStateFlow()

    init {
        startPollingSensorData()
    }

    private fun startPollingSensorData() {
        viewModelScope.launch {
            while (isActive) {
                // Fetch the latest buffer snapshot
                val snapshot: Array<AccelerometerSample> = AuditorDataBridge.getInstance().accelerometerBuffer.snapshot

                if (snapshot.isNotEmpty()) {
                    // Extract the last 500 Z-axis points for the graph
                    val zHistory = snapshot.takeLast(500).map { it.z }

                    // Run the physics analyzer to get the damping ratio (Structural Health)
                    val result = PhysicsAnalyzer.analyze(snapshot)
                    val healthScore = result?.efficiencyScore?.toFloat() ?: 100f

                    _uiState.value = _uiState.value.copy(
                        zAxisHistory = zHistory,
                        structuralHealthScore = healthScore
                    )
                }
                
                // Poll at ~30 FPS
                delay(33)
            }
        }
    }

    // Called by the VisionAnalyzer callback whenever a StrainResult is produced
    fun updateStrainResult(strainResult: StrainAnalyzer.StrainResult?) {
        strainResult?.let {
            _uiState.value = _uiState.value.copy(
                highDisplacementPoints = it.highDisplacementPoints
            )
        }
    }
}
