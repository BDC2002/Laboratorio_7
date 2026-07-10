package com.illareklab.demodata.data.remote.model

import kotlinx.serialization.Serializable

@Serializable
data class ErrorResponse(
    val message: String = "Error desconocido"
)