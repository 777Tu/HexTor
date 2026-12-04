package com.example.tor

import android.content.Context
import android.util.Log
import io.matthewnelson.kmp.tor.resource.exec.tor.ResourceLoaderTorExec
import io.matthewnelson.kmp.tor.runtime.*
import io.matthewnelson.kmp.tor.runtime.core.*
import io.matthewnelson.kmp.tor.runtime.core.config.TorOption
import io.matthewnelson.kmp.tor.runtime.core.ctrl.TorCmd
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume

enum class EmbeddedTorLifecycle {
    OFF,
    STARTING,
    BOOTSTRAPPING,
    READY,
    ERROR,
}

data class EmbeddedTorState(
    val lifecycle: EmbeddedTorLifecycle = EmbeddedTorLifecycle.OFF,
    val bootstrapPercent: Int = 0,
    val socksHost: String = "127.0.0.1",
    val socksPort: Int = 0,
    val statusLine: String = "Built-in Tor idle",
    val lastNotice: String = "",
    val errorMessage: String? = null,
) {
    val isReady: Boolean
        get() = lifecycle == EmbeddedTorLifecycle.READY && socksPort > 0
}

class EmbeddedTorManager private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(EmbeddedTorState())
    val state: StateFlow<EmbeddedTorState> = _state.asStateFlow()

    @Volatile
    private var runtime: TorRuntime? = null
    private val lock = Any()

    fun startIfNeeded() {
        val current = _state.value.lifecycle
        if (current == EmbeddedTorLifecycle.STARTING ||
            current == EmbeddedTorLifecycle.BOOTSTRAPPING ||
            current == EmbeddedTorLifecycle.READY
        ) {
            return
        }

        _state.update {
            it.copy(
                lifecycle = EmbeddedTorLifecycle.STARTING,
                bootstrapPercent = 0,
                statusLine = "Launching embedded Tor 0.4.9 daemon...",
                errorMessage = null,
            )
        }

        scope.launch {
            try {
                val torRuntime = getOrCreateRuntime()
                torRuntime.enqueue(
                    Action.StartDaemon,
                    OnFailure { t ->
                        Log.e(TAG, "Failed to start embedded Tor daemon", t)
                        _state.update {
                            it.copy(
                                lifecycle = EmbeddedTorLifecycle.ERROR,
                                statusLine = "Tor start failed: ${t.message ?: t::class.java.simpleName}",
                                errorMessage = t.message ?: t.toString(),
                            )
                        }
                    },
                    OnSuccess.noOp(),
                )
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to start embedded Tor daemon", t)
                _state.update {
                    it.copy(
                        lifecycle = EmbeddedTorLifecycle.ERROR,
                        statusLine = "Tor start failed: ${t.message ?: t::class.java.simpleName}",
                        errorMessage = t.message ?: t.toString(),
                    )
                }
            }
        }
    }

    fun stop() {
        val rt = runtime
        if (rt == null) {
            _state.update {
                EmbeddedTorState(
                    lifecycle = EmbeddedTorLifecycle.OFF,
                    statusLine = "Built-in Tor stopped",
                )
            }
            return
        }
        try {
            rt.enqueue(
                Action.StopDaemon,
                OnFailure { t ->
                    Log.w(TAG, "Error stopping Tor daemon", t)
                },
                OnSuccess {
                    _state.update {
                        EmbeddedTorState(
                            lifecycle = EmbeddedTorLifecycle.OFF,
                            statusLine = "Built-in Tor stopped",
                        )
                    }
                },
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Error stopping Tor daemon", t)
        }
    }

    suspend fun requestNewIdentity(): Boolean {
        val rt = runtime ?: return false
        return try {
            suspendCancellableCoroutine { cont ->
                rt.enqueue(
                    TorCmd.Signal.NewNym,
                    OnFailure { t ->
                        Log.w(TAG, "NewNym failed: ${t.message}")
                        if (cont.isActive) cont.resume(false)
                    },
                    OnSuccess {
                        if (cont.isActive) cont.resume(true)
                    },
                )
            }
        } catch (t: Throwable) {
            Log.w(TAG, "NewNym failed: ${t.message}")
            false
        }
    }

    private fun getOrCreateRuntime(): TorRuntime {
        runtime?.let { return it }
        synchronized(lock) {
            runtime?.let { return it }

            val workDir = File(appContext.filesDir, "tor_work").apply { mkdirs() }
            val cacheDir = File(appContext.cacheDir, "tor_cache").apply { mkdirs() }

            val env = TorRuntime.Environment.Builder(
                workDirectory = workDir,
                cacheDirectory = cacheDir,
                loader = ResourceLoaderTorExec::getOrCreate,
            )

            val built = TorRuntime.Builder(env) {
                observerStatic(RuntimeEvent.STATE, OnEvent.Executor.Immediate) { torState ->
                    handleTorState(torState)
                }

                observerStatic(RuntimeEvent.LISTENERS, OnEvent.Executor.Immediate) { listeners ->
                    val socks = listeners.socks
                    var parsedHost = "127.0.0.1"
                    var parsedPort = 0
                    for (entry in socks) {
                        val raw = entry.toString().trim()
                        val colon = raw.lastIndexOf(':')
                        if (colon > 0) {
                            val candidatePort = raw.substring(colon + 1).toIntOrNull()
                            if (candidatePort != null && candidatePort in 1..65535) {
                                parsedHost = raw.substring(0, colon)
                                    .removePrefix("[")
                                    .removeSuffix("]")
                                    .ifBlank { "127.0.0.1" }
                                parsedPort = candidatePort
                                break
                            }
                        }
                    }
                    if (parsedPort > 0) {
                        _state.update { prev ->
                            val nextLifecycle = if (prev.bootstrapPercent >= 100) {
                                EmbeddedTorLifecycle.READY
                            } else {
                                prev.lifecycle
                            }
                            prev.copy(
                                socksHost = parsedHost,
                                socksPort = parsedPort,
                                lifecycle = nextLifecycle,
                            )
                        }
                    }
                }

                observerStatic(RuntimeEvent.READY, OnEvent.Executor.Immediate) {
                    _state.update { prev ->
                        prev.copy(
                            lifecycle = if (prev.socksPort > 0) EmbeddedTorLifecycle.READY else prev.lifecycle,
                            bootstrapPercent = 100,
                            statusLine = if (prev.socksPort > 0) {
                                "Tor 0.4.9 active on ${prev.socksHost}:${prev.socksPort}"
                            } else {
                                "Tor bootstrapped (100%)"
                            },
                            errorMessage = null,
                        )
                    }
                }

                observerStatic(RuntimeEvent.ERROR, OnEvent.Executor.Immediate) { err ->
                    val msg = err.toString()
                    Log.w(TAG, "Tor RuntimeEvent.ERROR: $msg")
                    _state.update { prev ->
                        prev.copy(
                            errorMessage = msg,
                            statusLine = "Tor warning: ${msg.take(90)}",
                        )
                    }
                }

                observerStatic(TorEvent.NOTICE, OnEvent.Executor.Immediate) { notice ->
                    val line = notice.toString()
                    val pctMatch = BOOTSTRAP_REGEX.find(line)
                    val pct = pctMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
                    _state.update { prev ->
                        val nextPct = pct ?: prev.bootstrapPercent
                        val nextLifecycle = when {
                            nextPct >= 100 && prev.socksPort > 0 -> EmbeddedTorLifecycle.READY
                            pct != null -> EmbeddedTorLifecycle.BOOTSTRAPPING
                            else -> prev.lifecycle
                        }
                        val nextStatus = if (pct != null) {
                            if (pct >= 100 && prev.socksPort > 0) {
                                "Tor 0.4.9 active on ${prev.socksHost}:${prev.socksPort}"
                            } else {
                                "Connecting to Tor network ($pct%)..."
                            }
                        } else {
                            prev.statusLine
                        }
                        prev.copy(
                            lifecycle = nextLifecycle,
                            bootstrapPercent = nextPct,
                            statusLine = nextStatus,
                            lastNotice = line.take(180),
                        )
                    }
                }

                config { _ ->
                    TorOption.SocksPort.configure {
                        auto()
                    }
                }

                required(TorEvent.ERR)
                required(TorEvent.WARN)
                required(TorEvent.NOTICE)
            }

            runtime = built
            return built
        }
    }

    private fun handleTorState(torState: TorState) {
        val daemon = torState.daemon
        when (daemon) {
            is TorState.Daemon.Off -> {
                _state.update { prev ->
                    if (prev.lifecycle == EmbeddedTorLifecycle.ERROR) {
                        prev.copy(socksPort = 0)
                    } else {
                        prev.copy(
                            lifecycle = EmbeddedTorLifecycle.OFF,
                            bootstrapPercent = 0,
                            socksPort = 0,
                            statusLine = "Built-in Tor offline",
                        )
                    }
                }
            }
            is TorState.Daemon.Starting -> {
                _state.update { prev ->
                    prev.copy(
                        lifecycle = EmbeddedTorLifecycle.STARTING,
                        statusLine = "Starting embedded Tor daemon...",
                    )
                }
            }
            is TorState.Daemon.On -> {
                val pct = daemon.bootstrap.toInt().coerceIn(0, 100)
                _state.update { prev ->
                    val ready = pct >= 100 && prev.socksPort > 0
                    prev.copy(
                        lifecycle = if (ready) EmbeddedTorLifecycle.READY else EmbeddedTorLifecycle.BOOTSTRAPPING,
                        bootstrapPercent = maxOf(prev.bootstrapPercent, pct),
                        statusLine = if (ready) {
                            "Tor 0.4.9 active on ${prev.socksHost}:${prev.socksPort}"
                        } else {
                            "Bootstrapping Tor circuits ($pct%)..."
                        },
                        errorMessage = null,
                    )
                }
            }
            is TorState.Daemon.Stopping -> {
                _state.update { prev ->
                    prev.copy(
                        lifecycle = EmbeddedTorLifecycle.OFF,
                        statusLine = "Stopping embedded Tor...",
                    )
                }
            }
        }
    }

    companion object {
        private const val TAG = "EmbeddedTorManager"
        private val BOOTSTRAP_REGEX = Regex("Bootstrapped (\\d+)%")

        @Volatile
        private var INSTANCE: EmbeddedTorManager? = null

        fun getInstance(context: Context): EmbeddedTorManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: EmbeddedTorManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
