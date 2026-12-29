package com.driveos.launcher.data.license

const val PRO_PURCHASE_WHATSAPP_NUMBER = "5588981013722"
const val PRO_PURCHASE_WHATSAPP_DISPLAY = "(88) 98101-3722"
const val PRO_PURCHASE_WHATSAPP_URL =
    "https://wa.me/5588981013722?text=Quero%20comprar%20a%20vers%C3%A3o%20PRO%20do%20launcher"

enum class LicenseTier {
    FREE,
    PRO,
    PRO_MASTER;

    companion object {
        fun fromName(raw: String?): LicenseTier =
            entries.firstOrNull { it.name == raw } ?: FREE
    }
}

enum class LicenseSource {
    NONE,
    MASTER_LOCAL,
    REMOTE_CACHE;

    companion object {
        fun fromName(raw: String?): LicenseSource =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class ProFeature {
    OBD_II,
    NATIVE_GPS,
    BACKUP_RESTORE
}

data class LicenseState(
    val tier: LicenseTier = LicenseTier.FREE,
    val maskedKey: String? = null,
    val activatedAtEpochMs: Long? = null,
    val expiresAtEpochMs: Long? = null,
    val source: LicenseSource = LicenseSource.NONE,
    val deviceId: String = ""
) {
    val isExpired: Boolean
        get() = tier == LicenseTier.PRO &&
            expiresAtEpochMs != null &&
            System.currentTimeMillis() > expiresAtEpochMs

    val isPro: Boolean
        get() = tier == LicenseTier.PRO_MASTER || (tier == LicenseTier.PRO && !isExpired)

    val isMaster: Boolean
        get() = tier == LicenseTier.PRO_MASTER

    val badgeLabel: String
        get() = when {
            tier == LicenseTier.PRO_MASTER -> "PRO · MASTER"
            tier == LicenseTier.PRO && isExpired -> "EXPIRADA"
            tier == LicenseTier.PRO && expiresAtEpochMs != null -> "PRO · PROMO"
            tier == LicenseTier.PRO -> "PRO"
            else -> "GRÁTIS"
        }

    fun hasAccess(feature: ProFeature): Boolean = isPro
}

sealed interface LicenseActivationResult {
    data class Activated(val state: LicenseState) : LicenseActivationResult
    data class Invalid(val reason: String) : LicenseActivationResult
    data class NetworkError(val reason: String) : LicenseActivationResult
}
