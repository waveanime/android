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

@Serializable
data class UpdatePreferencesRequest(
    @SerialName("audio_lang") val audioLang: String? = null,
    @SerialName("subtitle_lang") val subtitleLang: String? = null,
    @SerialName("skip_op") val skipOp: Boolean? = null,
    @SerialName("skip_ed") val skipEd: Boolean? = null,
    @SerialName("skip_prev") val skipPrev: Boolean? = null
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

    val avatarUrl: String?
        get() = avatar?.takeIf { it.isNotBlank() }?.let { hash ->
            val ext = if (hash.startsWith("a_")) "gif" else "png"
            "https://cdn.discordapp.com/avatars/$id/$hash.$ext?size=256"
        }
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
