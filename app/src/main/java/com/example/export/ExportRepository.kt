package com.example.export

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.data.UserPreferencesRepository
import com.example.engine.ExportResult
import com.example.engine.ExportSettingsConfig
import com.example.engine.FrameCompositor
import com.example.engine.VideoExporter
import com.example.model.ProjectTimeline
import com.example.model.TimelineExportSegment
import com.example.viewmodel.ExportUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class ExportJobSpec(
    val projectTitle: String,
    val timeline: ProjectTimeline,
    val config: ExportSettingsConfig,
    val batchSegments: List<TimelineExportSegment>?,
    val compositor: FrameCompositor
)

/**
 * Process-scoped export state holder that survives Activity backgrounding,
 * configuration changes, and ViewModel recreation so Zuvio Cut can export
 * reliably in the background and re-sync the live Exporting UI on return.
 */
object ExportRepository {

    private val _exportState = MutableStateFlow<ExportUiState>(ExportUiState.Idle)
    val exportState: StateFlow<ExportUiState> = _exportState.asStateFlow()

    val isExporting: Boolean
        get() = _exportState.value is ExportUiState.Exporting

    private val exportScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var pendingSpec: ExportJobSpec? = null

    @Volatile
    private var activeJob: Job? = null

    @Volatile
    private var activeRunToken: Long = 0L

    fun startExport(context: Context, spec: ExportJobSpec) {
        val appContext = context.applicationContext
        cancelJobOnly()
        pendingSpec = spec
        val initMsg = if (spec.config.audioOnly) {
            "Preparing ${spec.config.audioFormat.label} audio export..."
        } else {
            "Preparing ${spec.config.resolution.label} @ ${spec.config.fps}fps export..."
        }
        _exportState.value = ExportUiState.Exporting(0.01f, initMsg)

        val intent = Intent(appContext, ExportForegroundService::class.java).apply {
            action = ExportForegroundService.ACTION_START_EXPORT
        }
        runCatching {
            ContextCompat.startForegroundService(appContext, intent)
        }.onFailure { err ->
            // Fallback directly inside process scope if OEM restricts foreground launch
            val fallbackSpec = consumePendingSpec() ?: spec
            launchExportExecution(
                appContext = appContext,
                spec = fallbackSpec,
                onProgressUpdate = { _, _, _ -> },
                onFinished = { _, _, _ -> }
            )
            if (err is SecurityException) {
                // Keep running via in-process fallback without surfacing a crash
            }
        }
    }

    fun cancelExport(context: Context) {
        cancelJobOnly()
        pendingSpec = null
        _exportState.value = ExportUiState.Idle
        val appContext = context.applicationContext
        val cancelIntent = Intent(appContext, ExportForegroundService::class.java).apply {
            action = ExportForegroundService.ACTION_CANCEL_EXPORT
        }
        runCatching { appContext.startService(cancelIntent) }
    }

    fun dismissCompletedOrError() {
        if (_exportState.value !is ExportUiState.Exporting) {
            _exportState.value = ExportUiState.Idle
        }
    }

    internal fun consumePendingSpec(): ExportJobSpec? {
        val spec = pendingSpec
        pendingSpec = null
        return spec
    }

    internal fun launchExportExecution(
        appContext: Context,
        spec: ExportJobSpec,
        onProgressUpdate: (progress: Float, title: String, message: String) -> Unit,
        onFinished: (finalState: ExportUiState, title: String, message: String) -> Unit
    ) {
        cancelJobOnly()
        val runToken = ++activeRunToken
        val exporter = VideoExporter(appContext, spec.compositor)
        val prefs = UserPreferencesRepository(appContext)

        activeJob = exportScope.launch {
            val totalParts = spec.batchSegments?.size ?: 1
            try {
                if (spec.batchSegments.isNullOrEmpty()) {
                    val result = exporter.exportProject(
                        projectTitle = spec.projectTitle,
                        timeline = spec.timeline,
                        config = spec.config
                    ) { progress, msg ->
                        if (runToken != activeRunToken) return@exportProject
                        val clamped = progress.coerceIn(0f, 1f)
                        _exportState.value = ExportUiState.Exporting(clamped, msg)
                        val pct = (clamped * 100f).roundToInt()
                        onProgressUpdate(clamped, "Exporting • $pct%", msg)
                    }
                    prefs.incrementExportCount()
                    if (runToken == activeRunToken) {
                        val doneState = ExportUiState.Completed(listOf(result))
                        _exportState.value = doneState
                        val subtitle = if (result.isStreamCopy) {
                            "Fast stream copy complete • ${result.fileName}"
                        } else {
                            "Saved ${result.fileName}"
                        }
                        onFinished(doneState, "Export Complete", subtitle)
                    }
                } else {
                    val results = mutableListOf<ExportResult>()
                    spec.batchSegments.forEachIndexed { idx, seg ->
                        val res = exporter.exportProject(
                            projectTitle = spec.projectTitle,
                            timeline = spec.timeline,
                            config = spec.config,
                            rangeStartMs = seg.startMs,
                            rangeEndMs = seg.endMs,
                            fileNameSuffix = "Part${seg.partNumber}"
                        ) { partProgress, msg ->
                            if (runToken != activeRunToken) return@exportProject
                            val overall = ((idx + partProgress) / totalParts).coerceIn(0f, 1f)
                            val pct = (overall * 100f).roundToInt()
                            val partPrefix = "Part ${idx + 1}/$totalParts"
                            val status = "${seg.label} (${idx + 1}/$totalParts) • $msg"
                            _exportState.value = ExportUiState.Exporting(overall, status)
                            onProgressUpdate(overall, "$partPrefix • $pct%", msg)
                        }
                        results.add(res)
                        prefs.incrementExportCount()
                    }
                    if (runToken == activeRunToken) {
                        val doneState = ExportUiState.Completed(results)
                        _exportState.value = doneState
                        val fastCount = results.count { it.isStreamCopy }
                        val summary = if (fastCount == results.size) {
                            "Exported ${results.size} parts via instant stream copy"
                        } else {
                            "Saved ${results.size} exported files"
                        }
                        onFinished(doneState, "Export Complete", summary)
                    }
                }
            } catch (ce: CancellationException) {
                if (runToken == activeRunToken) {
                    _exportState.value = ExportUiState.Idle
                    onFinished(ExportUiState.Idle, "Export Cancelled", "")
                }
                throw ce
            } catch (e: Exception) {
                if (runToken == activeRunToken) {
                    val errMsg = e.message ?: "Export failed on this device"
                    val errState = ExportUiState.Error(errMsg)
                    _exportState.value = errState
                    onFinished(errState, "Export Failed", errMsg)
                }
            } finally {
                if (runToken == activeRunToken) {
                    activeJob = null
                }
            }
        }
    }

    private fun cancelJobOnly() {
        activeRunToken++
        activeJob?.cancel()
        activeJob = null
    }
}
