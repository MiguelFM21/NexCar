package com.example.nexcar.auth

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.nexcar.R
import com.example.nexcar.auth.admin.AdminActivity
import com.example.nexcar.auth.data.ApiService
import com.example.nexcar.auth.data.NetworkClient
import com.example.nexcar.auth.data.model.LoginRequest
import com.example.nexcar.utils.AuthToken
import kotlinx.coroutines.*

class LoginActivity : AppCompatActivity() {
    private val api by lazy {
        NetworkClient.getApiService(this, ApiService::class.java)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        val edtUser  = findViewById<EditText>(R.id.edtUsername)
        val edtPass  = findViewById<EditText>(R.id.edtPassword)
        val btnLogin = findViewById<Button>(R.id.btnLogin)

        btnLogin.setOnClickListener {
            val u = edtUser.text.toString().trim()
            val p = edtPass.text.toString()
            if (u.isEmpty() || p.isEmpty()) {
                Toast.makeText(this, "Preencha todos os campos", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            CoroutineScope(Dispatchers.IO).launch {
                try {
                    // 1) login
                    val resp = api.login(LoginRequest(u, p))
                    if (!resp.isSuccessful || resp.body() == null) {
                        withContext(Dispatchers.Main) {
                            Toast.makeText(this@LoginActivity, "Credenciais inválidas", Toast.LENGTH_SHORT).show()
                        }
                        return@launch
                    }
                    val token = resp.body()!!.accessToken
                    AuthToken.save(this@LoginActivity, token)

                    // 2) obter perfil (Response<UserProfileResponse>)
                    val profResp = api.getProfile("Bearer $token")
                    if (!profResp.isSuccessful || profResp.body() == null) {
                        withContext(Dispatchers.Main) {
                            Toast.makeText(this@LoginActivity, "Não foi possível obter o perfil", Toast.LENGTH_SHORT).show()
                        }
                        return@launch
                    }
                    val profile = profResp.body()!!

                    // 3) escolhe ecrã
                    val next = if (profile.username == "admin" && profile.role == "admin") {
                        AdminActivity::class.java
                    } else {
                        com.example.nexcar.auth.ui.dashboard.DashboardActivity::class.java
                    }

                    withContext(Dispatchers.Main) {
                        startActivity(Intent(this@LoginActivity, next))
                        finish()
                    }

                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@LoginActivity, "Erro de rede", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
}
