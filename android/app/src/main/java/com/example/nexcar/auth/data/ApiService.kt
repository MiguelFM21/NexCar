package com.example.nexcar.auth.data

import com.example.nexcar.auth.data.model.SensorData
import com.example.nexcar.auth.data.model.CarResponse
import com.example.nexcar.auth.data.model.LoginRequest
import com.example.nexcar.auth.data.model.LoginResponse
import com.example.nexcar.auth.data.model.RegisterRequest
import com.example.nexcar.auth.data.model.UserProfileResponse
import com.example.nexcar.auth.data.model.FcmTokenRequest
import retrofit2.Call
import retrofit2.Response
import retrofit2.http.*

interface ApiService {
    @POST("api/v1/auth/register")
    suspend fun register(@Body req: RegisterRequest): Response<Void>

    @POST("api/v1/auth/login")
    suspend fun login(@Body req: LoginRequest): Response<LoginResponse>

    @GET("api/v1/me")
    suspend fun getProfile(@Header("Authorization") bearer: String): Response<UserProfileResponse>

    @GET("api/v1/cars")
    suspend fun getCars(@Header("Authorization") bearer: String): List<CarResponse>

    @POST("api/v1/cars")
    suspend fun addCar(
        @Header("Authorization") bearer: String,
        @Body body: Map<String, String>
    ): CarResponse

    @DELETE("api/v1/cars/{id}")
    suspend fun deleteCar(
        @Header("Authorization") bearer: String,
        @Path("id") carId: Int
    ): Response<Void>

    // paginação genérica
    @GET("api/v1/cars/{id}/sensors")
    suspend fun getSensorData(
        @Header("Authorization") bearer: String,
        @Path("id") carId: Int,
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 50
    ): List<SensorData>

    // endpoint para intervalo
    @GET("api/v1/cars/{id}/sensors")
    suspend fun getSensorDataPeriod(
        @Header("Authorization") bearer: String,
        @Path("id") carId: Int,
        @Query("start") startMillis: Long,
        @Query("end") endMillis: Long
    ): List<SensorData>

    // endpoint para atualizar token FCM
    @POST("user/fcm-token")
    fun updateFcmToken(
        @Header("Authorization") bearer: String,
        @Body body: FcmTokenRequest
    ): Call<Void>
}
