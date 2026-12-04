package com.routepilot.app.ui.screens.optimizer

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.routepilot.app.data.local.entity.RouteWithStops
import com.routepilot.app.data.model.OptimizeMethod
import com.routepilot.app.data.model.RouteEndpointMode
import com.routepilot.app.data.model.TravelMode
import com.routepilot.app.data.repository.RoutePilotRepository
import com.routepilot.app.domain.optimizer.OptimizationOptions
import com.routepilot.app.domain.optimizer.RouteOptimizerEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class OptimizeUiState(
    val routeWithStops: RouteWithStops? = null,
    val isLoading: Boolean = true,
    val isOptimizing: Boolean = false,
    val progressPercent: Int = 0,
    val progressStatus: String = "",
    val error: String? = null,
    val options: OptimizationOptions = OptimizationOptions()
)

sealed interface OptimizeEvent {
    data class Success(val message: String, val canUndo: Boolean) : OptimizeEvent
    data class Error(val message: String) : OptimizeEvent
}

@HiltViewModel
class OptimizeViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: RoutePilotRepository,
    private val optimizerEngine: RouteOptimizerEngine
) : ViewModel() {

    private val routeId: Long = savedStateHandle["routeId"] ?: -1L

    private val _uiState = MutableStateFlow(OptimizeUiState())
    val uiState: StateFlow<OptimizeUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<OptimizeEvent>()
    val events: SharedFlow<OptimizeEvent> = _events.asSharedFlow()

    init {
        loadRoute()
    }

    private fun loadRoute() {
        if (routeId <= 0L) {
            _uiState.update { it.copy(isLoading = false, error = "Invalid route ID") }
            return
        }

        viewModelScope.launch {
            repository.observeRouteWithStops(routeId).collect { routeWithStops ->
                if (routeWithStops == null) {
                    _uiState.update { it.copy(isLoading = false, error = "Route not found") }
                } else {
                    val r = routeWithStops.route
                    _uiState.update { current ->
                        current.copy(
                            routeWithStops = routeWithStops,
                            isLoading = false,
                            options = current.options.copy(
                                travelMode = r.travelMode,
                                useFerry = r.useFerry,
                                useTolls = r.useTolls,
                                useHighways = r.useHighways,
                                allowUTurn = r.allowUTurn,
                                startTime = r.startTime,
                                trafficDensityPercent = r.trafficDensityPercent,
                                startMode = r.startMode,
                                endMode = r.endMode,
                                backToStart = r.backToStart,
                                method = r.optimizeMethod
                            )
                        )
                    }
                }
            }
        }
    }

    fun updateStartMode(mode: RouteEndpointMode) {
        _uiState.update { it.copy(options = it.options.copy(startMode = mode)) }
    }

    fun updateEndMode(mode: RouteEndpointMode) {
        _uiState.update { it.copy(options = it.options.copy(endMode = mode)) }
    }

    fun updateBackToStart(backToStart: Boolean) {
        _uiState.update { it.copy(options = it.options.copy(backToStart = backToStart)) }
    }

    fun updateMethod(method: OptimizeMethod) {
        _uiState.update { it.copy(options = it.options.copy(method = method)) }
    }

    fun updateTravelMode(mode: TravelMode) {
        _uiState.update { it.copy(options = it.options.copy(travelMode = mode)) }
    }

    fun updateFerry(useFerry: Boolean) {
        _uiState.update { it.copy(options = it.options.copy(useFerry = useFerry)) }
    }

    fun updateTolls(useTolls: Boolean) {
        _uiState.update { it.copy(options = it.options.copy(useTolls = useTolls)) }
    }

    fun updateHighways(useHighways: Boolean) {
        _uiState.update { it.copy(options = it.options.copy(useHighways = useHighways)) }
    }

    fun updateUTurn(allowUTurn: Boolean) {
        _uiState.update { it.copy(options = it.options.copy(allowUTurn = allowUTurn)) }
    }

    fun updateStartTime(time: String) {
        _uiState.update { it.copy(options = it.options.copy(startTime = time)) }
    }

    fun updateTrafficDensity(density: Int) {
        _uiState.update { it.copy(options = it.options.copy(trafficDensityPercent = density.coerceIn(0, 100))) }
    }

    fun updateRecalculateKeepOrder(keep: Boolean) {
        _uiState.update { it.copy(options = it.options.copy(recalculateKeepOrder = keep)) }
    }

    fun runOptimization() {
        val current = _uiState.value
        val routeWithStops = current.routeWithStops ?: return
        val stops = routeWithStops.orderedStops
        if (stops.isEmpty()) {
            viewModelScope.launch {
                _events.emit(OptimizeEvent.Error("No stops to optimize."))
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isOptimizing = true,
                    progressPercent = 5,
                    progressStatus = "Starting optimization..."
                )
            }

            try {
                val updatedRoute = routeWithStops.route.copy(
                    travelMode = current.options.travelMode,
                    useFerry = current.options.useFerry,
                    useTolls = current.options.useTolls,
                    useHighways = current.options.useHighways,
                    allowUTurn = current.options.allowUTurn,
                    startTime = current.options.startTime,
                    trafficDensityPercent = current.options.trafficDensityPercent,
                    startMode = current.options.startMode,
                    endMode = if (current.options.backToStart) RouteEndpointMode.BACK_TO_START else current.options.endMode,
                    backToStart = current.options.backToStart,
                    optimizeMethod = current.options.method
                )

                val result = optimizerEngine.optimizeRoute(
                    route = updatedRoute,
                    stops = stops,
                    options = current.options,
                    onProgress = { percent, status ->
                        _uiState.update {
                            it.copy(progressPercent = percent, progressStatus = status)
                        }
                    }
                )

                // Persist the updated order and route configuration in Room
                val optimizedIds = result.optimizedStops.map { it.id }
                repository.applyOptimizedStopOrder(
                    route = updatedRoute,
                    optimizedStopIds = optimizedIds,
                    streetPolylineJson = result.streetPolylineJson
                )

                _uiState.update { it.copy(isOptimizing = false) }
                _events.emit(
                    OptimizeEvent.Success(
                        message = "Route optimized in ${result.executionTimeMs} ms (${result.optimizedStops.size} stops)",
                        canUndo = true
                    )
                )
            } catch (e: Exception) {
                _uiState.update { it.copy(isOptimizing = false) }
                _events.emit(OptimizeEvent.Error("Optimization failed: ${e.message}"))
            }
        }
    }
}
