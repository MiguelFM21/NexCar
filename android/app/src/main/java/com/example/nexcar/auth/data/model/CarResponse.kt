package com.example.nexcar.auth.data.model

import com.google.gson.annotations.SerializedName

data class CarResponse(
    val id: Int,
    val name: String,
    val owner: String,
    @SerializedName("created_at")
    val created_at: String
)
