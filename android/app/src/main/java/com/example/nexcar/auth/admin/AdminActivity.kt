package com.example.nexcar.auth.admin

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.nexcar.R
import com.example.nexcar.auth.WelcomeActivity
import com.example.nexcar.auth.ui.dashboard.CarDashboardActivity
import com.example.nexcar.auth.data.ApiService
import com.example.nexcar.auth.data.NetworkClient
import com.example.nexcar.utils.AuthToken
import kotlinx.coroutines.*

class AdminActivity : AppCompatActivity() {

    // API retrofit
    private val api by lazy {
        NetworkClient.getApiService(this, ApiService::class.java)
    }

    // adapter do RecyclerView
    private lateinit var adapter: CarsAdminAdapter

    // views
    private lateinit var rvCarsAdmin: RecyclerView
    private lateinit var btnLogoutAdmin: Button
    private lateinit var edtSearchClient: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_admin)

        // encontra as views
        rvCarsAdmin       = findViewById(R.id.rvCarsAdmin)
        btnLogoutAdmin   = findViewById(R.id.btnLogoutAdmin)
        edtSearchClient  = findViewById(R.id.edtSearchClient)

        // configura o RecyclerView
        rvCarsAdmin.layoutManager = LinearLayoutManager(this)
        adapter = CarsAdminAdapter(
            onDashboard = { carId ->
                startActivity(
                    Intent(this, CarDashboardActivity::class.java)
                        .putExtra("car_id", carId)
                )
            },
            onRemove = { carId ->
                // chama delete e recarrega
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val token = "Bearer ${AuthToken.get(this@AdminActivity)}"
                        api.deleteCar(token, carId)
                        loadCars()
                    } catch (e: Exception) {
                        withContext(Dispatchers.Main) {
                            Toast.makeText(
                                this@AdminActivity,
                                "Erro ao remover o carro",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            }
        )
        rvCarsAdmin.adapter = adapter

        // botão logout
        btnLogoutAdmin.setOnClickListener {
            AuthToken.clear(this)
            startActivity(Intent(this, WelcomeActivity::class.java))
            finish()
        }

        // filtro em tempo real
        edtSearchClient.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                adapter.filterByOwner(s.toString())
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        // carga inicial
        loadCars()
    }

    private fun loadCars() {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val token = "Bearer ${AuthToken.get(this@AdminActivity)}"
                val list = api.getCars(token)
                withContext(Dispatchers.Main) {
                    adapter.submitList(list)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        this@AdminActivity,
                        "Erro ao carregar carros",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }
}
