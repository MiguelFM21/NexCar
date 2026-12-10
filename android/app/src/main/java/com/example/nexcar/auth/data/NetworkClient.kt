package com.example.nexcar.auth.data

import android.content.Context
import com.example.nexcar.utils.AuthToken
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object NetworkClient {
    private const val BASE_URL = "http://COLOCAR_O_IP:3000/"

    private fun getOkHttpClient(context: Context): OkHttpClient =
        OkHttpClient.Builder()
            // Inject JWT automatically on every request
            .addInterceptor { chain ->
                val token = AuthToken.get(context)
                val req = chain.request().newBuilder()
                    .apply {
                        if (token != null) header("Authorization", "Bearer $token")
                    }
                    .build()
                chain.proceed(req)
            }
            .addInterceptor(HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BODY
            })
            .build()

    fun <T> getApiService(context: Context, clazz: Class<T>): T =
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(getOkHttpClient(context))
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(clazz)
}
