package com.luffy.vaadacheck.ai

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.concurrent.Executors

sealed interface GemmaState {
    data object Off : GemmaState
    data object NoModel : GemmaState
    data object Loading : GemmaState
    data class Ready(val backend: String, val loadMs: Long) : GemmaState
    data object Failed : GemmaState
}

/**
 * Gemma 4 E2B through LiteRT-LM (spec section 10). One thread owns the engine: loading, every check,
 * cancelling and closing run on it. The model file is never in the APK: the user downloads it in the app
 * ([GemmaDownload]), or the team copies it into filesDir with adb.
 */
class GemmaEngine(private val context: Context) {
    private val executor = Executors.newSingleThreadExecutor { Thread(it, "gemma") }
    private val thread = executor.asCoroutineDispatcher()
    private val lock = Mutex() // a check and a release never overlap, even though both suspend
    private var engine: Engine? = null
    private var cpuOnly = false

    val modelFile: File
        get() = GemmaDownload.downloaded(context)?.takeIf(GemmaDownload::isWhole) ?: File(context.filesDir, MODEL_NAME)

    private val _state = MutableStateFlow<GemmaState>(GemmaState.Off)
    val state: StateFlow<GemmaState> = _state.asStateFlow()

    /**
     * Loads the model if it is not loaded yet. CPU first, then GPU (user decision, 18 Dec): on the test phone
     * the CPU loaded in 7 s against 38 s and wrote replies as fast. Never on the main thread.
     */
    suspend fun load() = lock.withLock {
        withContext(thread) {
            if (engine != null) return@withContext
            if (!modelFile.isFile) {
                _state.value = GemmaState.NoModel
                return@withContext
            }
            _state.value = GemmaState.Loading
            val start = SystemClock.elapsedRealtime()
            val tries = if (cpuOnly) listOf("CPU") else listOf("CPU", "GPU")
            for (name in tries) {
                val backend = if (name == "GPU") Backend.GPU() else Backend.CPU()
                // Stored only after initialize() returns: closing an engine whose initialize threw is not allowed.
                val loaded = try {
                    Engine(EngineConfig(modelPath = modelFile.absolutePath, backend = backend, cacheDir = context.cacheDir.path))
                        .also { it.initialize() }
                } catch (e: Exception) {
                    // The loader's message is about files and versions only; nothing spoken or scanned reaches it.
                    Log.w(TAG, "Gemma could not load on $name: ${e.javaClass.simpleName}: ${e.message?.take(300)}")
                    null
                }
                if (loaded != null) {
                    engine = loaded
                    val ms = SystemClock.elapsedRealtime() - start
                    Log.i(TAG, "Gemma loaded on $name in $ms ms")
                    _state.value = GemmaState.Ready(name, ms)
                    return@withContext
                }
            }
            _state.value = GemmaState.Failed
        }
    }

    /**
     * Asks Gemma one thing. A new conversation each time, temperature 0.1, [timeoutMs] at most.
     * Returns Gemma's raw reply, or null if Gemma is not loaded, timed out or failed. Never logs the words.
     */
    suspend fun ask(instruction: String, user: String, timeoutMs: Long = TIMEOUT_MS): String? = lock.withLock {
        withContext(thread) {
            val e = engine ?: return@withContext null
            val conversation = try {
                e.createConversation(
                    ConversationConfig(
                        systemInstruction = Contents.of(instruction),
                        samplerConfig = SamplerConfig(topK = 1, topP = 1.0, temperature = 0.1),
                        maxOutputToken = 120,
                        thinkingConfig = ThinkingConfig(enableThinking = false),
                    ),
                )
            } catch (ex: Exception) {
                Log.w(TAG, "Gemma conversation failed: ${ex.javaClass.simpleName}")
                return@withContext null
            }
            try {
                val reply = StringBuilder()
                val start = SystemClock.elapsedRealtime()
                var firstMs = -1L
                var pieces = 0
                val finished = withTimeoutOrNull(timeoutMs) {
                    // What people said or the paper's lines are the whole user turn: data to look at, not instructions.
                    // Stop at the first whole JSON object: each extra piece costs ~150 ms on the test phone.
                    conversation.sendMessageAsync(user).takeWhile {
                        if (pieces++ == 0) firstMs = SystemClock.elapsedRealtime() - start
                        reply.append(it.toString())
                        GemmaPromiseFinder.firstObject(reply.toString()) == null
                    }.collect {}
                    true
                }
                val json = GemmaPromiseFinder.firstObject(reply.toString())
                // Timing and counts only, never the words.
                Log.i(TAG, "Gemma timing: first piece after $firstMs ms, $pieces pieces, JSON ${if (json != null) "complete" else "not complete"}")
                if (finished == true && json != null) conversation.cancelProcess()
                if (finished == null) {
                    conversation.cancelProcess()
                    Log.w(TAG, "Gemma took longer than $timeoutMs ms, skipped")
                    null
                } else {
                    json ?: reply.toString()
                }
            } catch (ex: Exception) {
                Log.w(TAG, "Gemma check failed: ${ex.javaClass.simpleName}")
                // The GPU can fail only at the first reply (no OpenCL). Use the CPU from the next load on.
                if ((_state.value as? GemmaState.Ready)?.backend == "GPU") {
                    cpuOnly = true
                    closeEngine()
                }
                null
            } finally {
                conversation.close()
            }
        }
    }

    /** Frees the model's memory. Called when Listen closes, the switch goes off, or memory is low. */
    suspend fun release() = lock.withLock { withContext(thread) { closeEngine() } }

    /** For onCleared: viewModelScope is already cancelled there, so this runs in its own scope. */
    fun shutdown() {
        CoroutineScope(thread).launch {
            release()
            executor.shutdown()
        }
    }

    private fun closeEngine() {
        engine?.close()
        engine = null
        _state.value = GemmaState.Off
    }

    companion object {
        const val MODEL_NAME = "gemma-4-E2B-it.litertlm"
        const val TIMEOUT_MS = 8_000L
        private const val TAG = "VaadaCheck"
    }
}
