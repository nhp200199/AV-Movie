package com.av.movie.core.analytics

import android.content.SharedPreferences
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class InstallIdProvider internal constructor(
    private val prefs: SharedPreferences,
    private val uuidGenerator: () -> String
) {
    @Inject
    constructor(prefs: SharedPreferences) : this(
        prefs = prefs,
        uuidGenerator = { UUID.randomUUID().toString() }
    )

    @Volatile
    private var cachedInstallId: String? = null

    fun getOrCreateInstallId(): String {
        cachedInstallId?.let { return it }
        return synchronized(this) {
            cachedInstallId?.let { return it }
            val existing = prefs.getString(KEY_ANALYTICS_INSTALL_ID, null)?.trim()
            val resolved = if (!existing.isNullOrEmpty()) {
                existing
            } else {
                uuidGenerator().also { generated ->
                    prefs.edit()
                        .putString(KEY_ANALYTICS_INSTALL_ID, generated)
                        .apply()
                }
            }
            cachedInstallId = resolved
            resolved
        }
    }

    companion object {
        const val KEY_ANALYTICS_INSTALL_ID = "analytics_install_id"
    }
}