package com.driveos.feature.gps.ui

import android.content.Context
import org.maplibre.android.MapLibre
import org.maplibre.android.offline.OfflineManager
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Thread-safe LAZY initializer for MapLibre.
 * Never call from `Application.onCreate()` — only when the user enables GPS and renders a MapView.
 */
object MapLibreInitializer {

    private val initialized = AtomicBoolean(false)

    fun ensureInitialized(context: Context) {
        if (initialized.compareAndSet(false, true)) {
            runCatching {
                MapLibre.getInstance(context.applicationContext)
            }.onFailure {
                initialized.set(false)
            }
        }
    }

    fun isInitialized(): Boolean = initialized.get()

    fun applyCacheLimit(context: Context, maxMb: Int) {
        if (!initialized.get()) return
        runCatching {
            val bytes = maxMb.toLong() * 1024L * 1024L
            OfflineManager.getInstance(context.applicationContext)
                .setMaximumAmbientCacheSize(bytes, object : OfflineManager.FileSourceCallback {
                    override fun onSuccess() = Unit
                    override fun onError(message: String) = Unit
                })
        }
    }

    fun clearAmbientCache(context: Context, onComplete: (Boolean) -> Unit = {}) {
        if (!initialized.get()) {
            onComplete(true)
            return
        }
        runCatching {
            OfflineManager.getInstance(context.applicationContext)
                .clearAmbientCache(object : OfflineManager.FileSourceCallback {
                    override fun onSuccess() = onComplete(true)
                    override fun onError(message: String) = onComplete(false)
                })
        }.onFailure {
            onComplete(false)
        }
    }
}
