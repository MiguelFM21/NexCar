package com.example.nexcar.auth

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import com.example.nexcar.R
import com.example.nexcar.auth.admin.AdminActivity
import com.example.nexcar.auth.data.ApiService
import com.example.nexcar.auth.data.NetworkClient
import com.example.nexcar.auth.ui.dashboard.DashboardActivity
import com.example.nexcar.utils.AuthToken
import kotlinx.coroutines.*

class WelcomeActivity : AppCompatActivity() {
    private val api by lazy {
        NetworkClient.getApiService(this, ApiService::class.java)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        AuthToken.get(this)?.let { token ->
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val profResp = api.getProfile("Bearer $token")
                    if (profResp.isSuccessful && profResp.body() != null) {
                        val profile = profResp.body()!!
                        val next = if (profile.username == "admin" && profile.role == "admin") {
                            AdminActivity::class.java
                        } else {
                            DashboardActivity::class.java
                        }
                        withContext(Dispatchers.Main) {
                            startActivity(Intent(this@WelcomeActivity, next))
                            finish()
                        }
                        return@launch
                    }
                } catch (_: Exception) {
                    AuthToken.clear(this@WelcomeActivity)
                }
            }
        }

        setContentView(R.layout.activity_welcome)
        findViewById<Button>(R.id.btnEntrar).setOnClickListener {
            startActivity(Intent(this, LoginActivity::class.java))
        }
        findViewById<Button>(R.id.btnRegistar).setOnClickListener {
            startActivity(Intent(this, ActivityRegister::class.java))
        }
    }
}
