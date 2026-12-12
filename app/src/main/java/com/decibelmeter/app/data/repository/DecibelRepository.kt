package com.decibelmeter.app.data.repository

import com.decibelmeter.app.data.local.AudioCaptureEngine
import com.decibelmeter.app.domain.model.DecibelLevel
import com.decibelmeter.app.domain.model.SessionStats
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 分贝测量数据仓库
 * 参考: iama2z/Glyph-Decibel-Meter 的数据管道设计
 */
@Singleton
class DecibelRepository @Inject constructor(
    private val audioCaptureEngine: AudioCaptureEngine
) {
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    // 首页数据状态
    private val _currentLevel = MutableStateFlow(DecibelLevel())
    val currentLevel: StateFlow<DecibelLevel> = _currentLevel.asStateFlow()

    // 测量进行中
    private val _isMeasuring = MutableStateFlow(false)
    val isMeasuring: StateFlow<Boolean> = _isMeasuring.asStateFlow()

    // 历史数据 (最近 100 个采样点)
    private val _history = MutableStateFlow<List<Float>>(emptyList())
    val history: StateFlow<List<Float>> = _history.asStateFlow()

    private var captureJob: Job? = null
    private var stats = SessionStats()
    private val historyBuffer = ArrayDeque<Float>(100)
    private var session = 0L

    /** 开始测量 */
    @Synchronized
    fun startMeasuring() {
        if (_isMeasuring.value) return

        // 重置统计值
        resetStats()
        _isMeasuring.value = true

        val current = ++session
        val previous = captureJob
        captureJob = scope.launch {
            try {
                previous?.join()
                audioCaptureEngine.windows().collect { window ->
                    synchronized(this@DecibelRepository) {
                        if (session != current) return@collect
                        if (historyBuffer.size == 100) historyBuffer.removeFirst()
                        historyBuffer.addLast(window.db)
                        _history.value = historyBuffer.toList()
                        _currentLevel.value = stats.add(window.db, window.samples, window.rate)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // The microphone may be unavailable. Leave the last result visible.
            } finally {
                synchronized(this@DecibelRepository) {
                    if (session == current) _isMeasuring.value = false
                }
            }
        }
    }

    /** 停止测量 */
    @Synchronized
    fun stopMeasuring() {
        if (!_isMeasuring.value) return
        session++
        captureJob?.cancel()
        audioCaptureEngine.stopCapturing()
        _isMeasuring.value = false
    }

    /** 重置统计数据，保留历史 */
    @Synchronized
    fun resetStats() {
        stats = SessionStats()
        _currentLevel.value = DecibelLevel()
    }

    /** 清除历史 */
    @Synchronized
    fun clearHistory() {
        historyBuffer.clear()
        _history.value = emptyList()
    }

    /** 设置校准偏移 */
    fun setCalibration(offsetDb: Float) {
        audioCaptureEngine.setCalibrationOffset(offsetDb)
    }

    fun getCalibration(): Float = audioCaptureEngine.getCalibrationOffset()

    /** 释放资源 */
    fun release() {
        stopMeasuring()
        scope.cancel()
    }
}
