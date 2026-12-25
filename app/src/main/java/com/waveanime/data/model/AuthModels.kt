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
            val ext = if (hash.startsWith("a_")) "gif" else "png"
            "https://cdn.discordapp.com/avatars/$id/$hash.$ext?size=256"
        }

    val bannerUrl: String?
        get() = banner?.takeIf { it.isNotBlank() }?.let { hash ->
            val ext = if (hash.startsWith("a_")) "gif" else "png"
            "https://cdn.discordapp.com/banners/$id/$hash.$ext?size=600"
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
