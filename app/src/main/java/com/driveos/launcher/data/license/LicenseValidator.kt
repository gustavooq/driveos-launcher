package com.driveos.launcher.data.license

import java.security.MessageDigest

/**
 * Contract for the future online license validation backend.
 * Once validated online, the activation is cached and signed locally
 * so the head unit can run 100% offline forever.
 */
interface RemoteLicenseClient {
    suspend fun validateKey(rawKey: String, deviceId: String): LicenseActivationResult
}

class UnconfiguredRemoteLicenseClient : RemoteLicenseClient {
    override suspend fun validateKey(rawKey: String, deviceId: String): LicenseActivationResult {
        return LicenseActivationResult.Invalid(
            "Chave inválida. Verifique o código ou adquira sua licença PRO pelo WhatsApp."
        )
    }
}

object MasterKeyVerifier {
    private const val MASTER_SALT = "DriveOS::MasterKey::v1::"
    private const val INTEGRITY_SALT = "DriveOS::LicenseSeal::v1::"
    private const val INTEGRITY_SALT_V2 = "DriveOS::LicenseSeal::v2::"

    // Precomputed salted SHA-256 digest (plaintext key is never shipped in the APK).
    private const val MASTER_KEY_SHA256_HEX =
        "72ead71ce77762d6d7be935e682a280ff54f608886c57d21a279fa507d292591"

    fun isMasterKey(rawInput: String): Boolean {
        val candidate = rawInput.trim()
        if (candidate.isEmpty()) return false
        val actualHash = sha256Bytes(MASTER_SALT + candidate)
        val expectedHash = hexToBytes(MASTER_KEY_SHA256_HEX)
        return MessageDigest.isEqual(actualHash, expectedHash)
    }

    fun maskKey(rawKey: String): String {
        val trimmed = rawKey.trim()
        if (trimmed.length <= 4) return "••••"
        val prefix = trimmed.take(3)
        val suffix = trimmed.takeLast(2)
        return "$prefix••••$suffix"
    }

    fun computeIntegrityTag(
        tier: LicenseTier,
        source: LicenseSource,
        activatedAtEpochMs: Long,
        deviceId: String,
        expiresAtEpochMs: Long? = null
    ): String {
        // v2 inclui a expiração no selo: apagar/alterar a data invalida a licença local.
        val payload =
            "$INTEGRITY_SALT_V2${tier.name}|${source.name}|$activatedAtEpochMs|${expiresAtEpochMs ?: 0L}|$deviceId"
        return bytesToHex(sha256Bytes(payload))
    }

    fun verifyIntegrityTag(
        expectedTag: String?,
        tier: LicenseTier,
        source: LicenseSource,
        activatedAtEpochMs: Long,
        deviceId: String,
        expiresAtEpochMs: Long? = null
    ): Boolean {
        if (expectedTag.isNullOrBlank()) return false
        val computed = computeIntegrityTag(tier, source, activatedAtEpochMs, deviceId, expiresAtEpochMs)
        if (MessageDigest.isEqual(
                computed.toByteArray(Charsets.UTF_8),
                expectedTag.toByteArray(Charsets.UTF_8)
            )
        ) return true
        // Compatibilidade: selo v1 (sem expiração) só vale para licença permanente
        // ativada antes desta atualização, para não obrigar o cliente pago a reativar.
        if (expiresAtEpochMs != null) return false
        val legacyPayload = "$INTEGRITY_SALT${tier.name}|${source.name}|$activatedAtEpochMs|$deviceId"
        val legacy = bytesToHex(sha256Bytes(legacyPayload))
        return MessageDigest.isEqual(
            legacy.toByteArray(Charsets.UTF_8),
            expectedTag.toByteArray(Charsets.UTF_8)
        )
    }

    private fun sha256Bytes(input: String): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(input.toByteArray(Charsets.UTF_8))
    }

    private fun bytesToHex(bytes: ByteArray): String =
        bytes.joinToString(separator = "") { b -> "%02x".format(b) }

    private fun hexToBytes(hex: String): ByteArray {
        val len = hex.length / 2
        val result = ByteArray(len)
        for (i in 0 until len) {
            val hi = Character.digit(hex[i * 2], 16)
            val lo = Character.digit(hex[i * 2 + 1], 16)
            result[i] = ((hi shl 4) or lo).toByte()
        }
        return result
    }
}
