package com.driveos.launcher.data.license

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.licenseDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "driveos_license_prefs"
)

class LicenseRepository(
    private val context: Context,
    private val remoteClient: RemoteLicenseClient = UnconfiguredRemoteLicenseClient()
) {

    private object Keys {
        val TIER = stringPreferencesKey("license_tier")
        val MASKED_KEY = stringPreferencesKey("license_masked_key")
        val ACTIVATED_AT_MS = longPreferencesKey("license_activated_at_ms")
        val EXPIRES_AT_MS = longPreferencesKey("license_expires_at_ms")
        val SOURCE = stringPreferencesKey("license_source")
        val DEVICE_ID = stringPreferencesKey("license_device_id")
        val INTEGRITY_TAG = stringPreferencesKey("license_integrity_tag")
    }

    val licenseStateFlow: Flow<LicenseState> = context.licenseDataStore.data.map { prefs ->
        decodeVerifiedState(prefs)
    }

    suspend fun getCurrentState(): LicenseState = licenseStateFlow.first()

    suspend fun activateKey(rawKey: String): LicenseActivationResult {
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) {
            return LicenseActivationResult.Invalid("Digite uma chave de licença válida.")
        }

        val deviceId = getOrCreateDeviceId()

        if (MasterKeyVerifier.isMasterKey(trimmed)) {
            val activatedAt = System.currentTimeMillis()
            val state = LicenseState(
                tier = LicenseTier.PRO_MASTER,
                maskedKey = MasterKeyVerifier.maskKey(trimmed),
                activatedAtEpochMs = activatedAt,
                source = LicenseSource.MASTER_LOCAL,
                deviceId = deviceId
            )
            persistState(state)
            return LicenseActivationResult.Activated(state)
        }

        val remoteResult = remoteClient.validateKey(trimmed, deviceId)
        if (remoteResult is LicenseActivationResult.Activated) {
            val verifiedState = remoteResult.state.copy(
                maskedKey = remoteResult.state.maskedKey ?: MasterKeyVerifier.maskKey(trimmed),
                activatedAtEpochMs = remoteResult.state.activatedAtEpochMs ?: System.currentTimeMillis(),
                expiresAtEpochMs = remoteResult.state.expiresAtEpochMs,
                source = LicenseSource.REMOTE_CACHE,
                deviceId = deviceId
            )
            persistState(verifiedState)
            return LicenseActivationResult.Activated(verifiedState)
        }
        return remoteResult
    }

    suspend fun deactivateLicense() {
        context.licenseDataStore.edit { prefs ->
            prefs.remove(Keys.TIER)
            prefs.remove(Keys.MASKED_KEY)
            prefs.remove(Keys.ACTIVATED_AT_MS)
            prefs.remove(Keys.EXPIRES_AT_MS)
            prefs.remove(Keys.SOURCE)
            prefs.remove(Keys.INTEGRITY_TAG)
        }
    }

    private suspend fun persistState(state: LicenseState) {
        val activatedAt = state.activatedAtEpochMs ?: System.currentTimeMillis()
        val tag = MasterKeyVerifier.computeIntegrityTag(
            tier = state.tier,
            source = state.source,
            activatedAtEpochMs = activatedAt,
            deviceId = state.deviceId,
            expiresAtEpochMs = state.expiresAtEpochMs
        )
        context.licenseDataStore.edit { prefs ->
            prefs[Keys.DEVICE_ID] = state.deviceId
            prefs[Keys.TIER] = state.tier.name
            if (state.maskedKey != null) {
                prefs[Keys.MASKED_KEY] = state.maskedKey
            } else {
                prefs.remove(Keys.MASKED_KEY)
            }
            prefs[Keys.ACTIVATED_AT_MS] = activatedAt
            if (state.expiresAtEpochMs != null) {
                prefs[Keys.EXPIRES_AT_MS] = state.expiresAtEpochMs
            } else {
                prefs.remove(Keys.EXPIRES_AT_MS)
            }
            prefs[Keys.SOURCE] = state.source.name
            prefs[Keys.INTEGRITY_TAG] = tag
        }
    }

    private fun decodeVerifiedState(prefs: Preferences): LicenseState {
        val deviceId = prefs[Keys.DEVICE_ID] ?: resolveFallbackAndroidId()
        val tier = LicenseTier.fromName(prefs[Keys.TIER])
        if (tier == LicenseTier.FREE) {
            return LicenseState(tier = LicenseTier.FREE, deviceId = deviceId)
        }

        val source = LicenseSource.fromName(prefs[Keys.SOURCE])
        val activatedAt = prefs[Keys.ACTIVATED_AT_MS] ?: 0L
        val expiresAt = prefs[Keys.EXPIRES_AT_MS]?.takeIf { it > 0L }
        val tag = prefs[Keys.INTEGRITY_TAG]

        val valid = MasterKeyVerifier.verifyIntegrityTag(
            expectedTag = tag,
            tier = tier,
            source = source,
            activatedAtEpochMs = activatedAt,
            deviceId = deviceId,
            expiresAtEpochMs = expiresAt
        )
        if (!valid) {
            return LicenseState(tier = LicenseTier.FREE, deviceId = deviceId)
        }

        return LicenseState(
            tier = tier,
            maskedKey = prefs[Keys.MASKED_KEY],
            activatedAtEpochMs = activatedAt,
            expiresAtEpochMs = expiresAt,
            source = source,
            deviceId = deviceId
        )
    }

    private suspend fun getOrCreateDeviceId(): String {
        val current = context.licenseDataStore.data.first()[Keys.DEVICE_ID]
        if (!current.isNullOrBlank()) return current

        val generated = resolveFallbackAndroidId().ifBlank { UUID.randomUUID().toString() }
        context.licenseDataStore.edit { prefs ->
            if (prefs[Keys.DEVICE_ID].isNullOrBlank()) {
                prefs[Keys.DEVICE_ID] = generated
            }
        }
        return generated
    }

    @SuppressLint("HardwareIds")
    private fun resolveFallbackAndroidId(): String {
        return runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: ""
    }
}
