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
import com.example.nexcar.auth.data.model.RegisterRequest
import com.example.nexcar.utils.AuthToken
import kotlinx.coroutines.*

class ActivityRegister : AppCompatActivity() {
    private val api by lazy {
        NetworkClient.getApiService(this, ApiService::class.java)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        val btn   = findViewById<Button>(R.id.btnRegister)
        val userE = findViewById<EditText>(R.id.edtUsername)
        val passE = findViewById<EditText>(R.id.edtPassword)

        btn.setOnClickListener {
            val u = userE.text.toString().trim()
            val p = passE.text.toString()
            if (u.isEmpty() || p.isEmpty()) {
                Toast.makeText(this, "Preencha todos os campos", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            CoroutineScope(Dispatchers.IO).launch {
                try {
                    // 1) registo
                    val reg = api.register(RegisterRequest(u, p))
                    if (!reg.isSuccessful) {
                        withContext(Dispatchers.Main) {
                            Toast.makeText(this@ActivityRegister, "Utilizador já existe", Toast.LENGTH_SHORT).show()
                        }
                        return@launch
                    }

                    // 2) login automático
                    val loginResp = api.login(LoginRequest(u, p))
                    if (!loginResp.isSuccessful || loginResp.body() == null) {
                        withContext(Dispatchers.Main) {
                            Toast.makeText(this@ActivityRegister, "Falha no login", Toast.LENGTH_SHORT).show()
                        }
                        return@launch
                    }
                    val token = loginResp.body()!!.accessToken
                    AuthToken.save(this@ActivityRegister, token)

                    // 3) perfil
                    val profResp = api.getProfile("Bearer $token")
                    if (!profResp.isSuccessful || profResp.body() == null) {
                        withContext(Dispatchers.Main) {
                            Toast.makeText(this@ActivityRegister, "Não foi possível obter perfil", Toast.LENGTH_SHORT).show()
                        }
                        return@launch
                    }
                    val profile = profResp.body()!!

                    // 4) escolhe ecrã
                    val next = if (profile.username == "admin" && profile.role == "admin") {
                        AdminActivity::class.java
                    } else {
                        com.example.nexcar.auth.ui.dashboard.DashboardActivity::class.java
                    }

                    withContext(Dispatchers.Main) {
                        startActivity(Intent(this@ActivityRegister, next))
                        finish()
                    }

                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@ActivityRegister, "Erro de rede", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
}
