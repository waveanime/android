package com.waveanime.data.model

import kotlinx.serialization.Serializable

@Serializable
data class GenreItem(
    val id: Int,
    val name: String,
    val description: String? = null
)