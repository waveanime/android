package com.waveanime.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TokenResponse(
    val token: String
)

@Serializable
data class UserPreferences(
    val locale: String = "fr",
    @SerialName("audio_lang") val audioLang: String = "jpn",
    @SerialName("subtitle_lang") val subtitleLang: String? = "fra",
    @Serializable(with = FlexibleBooleanSerializer::class)
    @SerialName("skip_op") val skipOp: Boolean = false,
    @Serializable(with = FlexibleBooleanSerializer::class)
    @SerialName("skip_ed") val skipEd: Boolean = false,
    @Serializable(with = FlexibleBooleanSerializer::class)
    @SerialName("skip_prev") val skipPrev: Boolean = true
)

data class UpdatePreferencesRequest(
    val audioLang: String? = null,
    val subtitleLang: String? = null,
    val updateSubtitleLang: Boolean = false,
    val skipOp: Boolean? = null,
    val skipEd: Boolean? = null,
    val skipPrev: Boolean? = null
)

@Serializable
data class UserProfile(
    val id: String,
    val username: String,
    @SerialName("global_name") val globalName: String? = null,
    val avatar: String? = null,
    @SerialName("avatar_decoration_asset") val avatarDecorationAsset: String? = null,
    val banner: String? = null,
    val flags: Int = 0,
    val locale: String = "fr",
    @SerialName("session_id") val sessionId: String? = null,
    val preferences: UserPreferences? = null
) {
    val displayName: String
        get() = globalName?.takeIf { it.isNotBlank() } ?: username

    val isStaff: Boolean
        get() = (flags and 1) != 0

    val avatarUrl: String?
        get() = avatar?.takeIf { it.isNotBlank() }?.let { hash ->
            val ext = if (hash.startsWith("a_")) "gif" else "webp"
            "https://cdn.discordapp.com/avatars/$id/$hash.$ext?size=256"
        }

    val bannerUrl: String?
        get() = banner?.takeIf { it.isNotBlank() }?.let { hash ->
            val isAnimated = hash.startsWith("a_")
            val ext = if (isAnimated) "gif" else "webp"
            val size = if (isAnimated) 480 else 512
            "https://cdn.discordapp.com/banners/$id/$hash.$ext?size=$size"
        }
}

@Serializable
data class UserSession(
    val id: String,
    @SerialName("created_timestamp") val createdTimestamp: Long? = null,
    @SerialName("last_used_timestamp") val lastUsedTimestamp: Long? = null,
    val os: String? = null,
    val browser: String? = null,
    val platform: String? = null,
    val country: String? = null,
    val subdivision: String? = null,
    val city: String? = null
) {
    val deviceLabel: String
        get() = listOfNotNull(
            browser?.takeIf { it.isNotBlank() },
            os?.takeIf { it.isNotBlank() }
        ).joinToString(" sur ").ifBlank { platform?.takeIf { it.isNotBlank() } ?: "Appareil WaveAnime" }

    val locationLabel: String?
        get() = listOfNotNull(
            city?.takeIf { it.isNotBlank() },
            country?.takeIf { it.isNotBlank() }
        ).joinToString(", ").takeIf { it.isNotBlank() }
}

@Serializable
data class RemoteHelloPayload(
    val code: String
)

@Serializable
data class RemoteClaimedPayload(
    val id: String,
    val username: String,
    val avatar: String? = null
) {
    val avatarUrl: String?
        get() = avatar?.takeIf { it.isNotBlank() }?.let { hash ->
            val ext = if (hash.startsWith("a_")) "gif" else "png"
            "https://cdn.discordapp.com/avatars/$id/$hash.$ext?size=128"
        }
}

@Serializable
data class RemoteDeviceMeta(
    val os: String? = null,
    val browser: String? = null,
    val platform: String? = null
)

@Serializable
data class RemoteLocationMeta(
    val country: String? = null,
    val subdivision: String? = null,
    val city: String? = null
)

@Serializable
data class RemoteClaimMeta(
    val device: RemoteDeviceMeta? = null,
    val location: RemoteLocationMeta? = null
)

@Serializable
data class RemoteClaimResponse(
    val meta: RemoteClaimMeta? = null
)

private val ACTIVATE_CODE_QUERY_REGEX = Regex("""(?:[?&])code=(\d{6})(?:&|$)""", RegexOption.IGNORE_CASE)

/**
 * Extracts a 6-digit remote activation code from either a QR code URL
 * (e.g. "https://waveanime.fr/activate?code=123456") or a plain 6-digit string ("123 456").
 */
fun extractRemoteActivationCode(raw: String?): String? {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return null

    ACTIVATE_CODE_QUERY_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }

    val digitsOnly = trimmed.filter { it.isDigit() }
    if (digitsOnly.length == 6 && trimmed.all { it.isDigit() || it.isWhitespace() || it == '-' }) {
        return digitsOnly
    }
    return null
}
