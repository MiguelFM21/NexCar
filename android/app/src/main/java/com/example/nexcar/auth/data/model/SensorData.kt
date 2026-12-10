package com.example.nexcar.auth.data.model

data class SensorData(
    val time: String,
    val temperature: Float,
    val humidity: Float,
    val distance: Float,
    val fire: Int,
    val colisao: Int,
    val rain: Int,
    val movement: Int
)
