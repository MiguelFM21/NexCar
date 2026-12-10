package com.example.nexcar.auth.ui.dashboard

import android.content.Intent
import android.os.Bundle
import android.widget.*
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Observer
import com.example.nexcar.R
import com.example.nexcar.auth.WelcomeActivity
import com.example.nexcar.utils.AuthToken


class DashboardActivity : AppCompatActivity() {
    private val vm: DashboardViewModel by viewModels()

    private lateinit var btnLogout: Button
    private lateinit var listView: ListView
    private lateinit var emptyView: TextView
    private lateinit var edtCarName: EditText
    private lateinit var btnAddCar: Button
    private lateinit var adapter: ArrayAdapter<String>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dashboard)

        // Inicializa views
        btnLogout   = findViewById(R.id.btnLogoutClient)
        listView    = findViewById(R.id.listCars)
        emptyView   = findViewById(R.id.emptyView)
        edtCarName  = findViewById(R.id.edtCarName)
        btnAddCar   = findViewById(R.id.btnAddCar)

        // Logout
        btnLogout.setOnClickListener {
            AuthToken.clear(this)
            startActivity(Intent(this, WelcomeActivity::class.java))
            finish()
        }

        // Configura empty view e adapter
        listView.emptyView = emptyView
        adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, mutableListOf())
        listView.adapter = adapter

        // Clicar num carro abre CarDashboardActivity
        listView.setOnItemClickListener { _, _, pos, _ ->
            val (id, _) = vm.cars.value!![pos]
            startActivity(
                Intent(this, CarDashboardActivity::class.java)
                    .putExtra("car_id", id)
            )
        }

        // Adicionar novo carro
        btnAddCar.setOnClickListener {
            val name = edtCarName.text.toString().trim()
            if (name.isNotEmpty()) {
                vm.addCar(name, this)
                edtCarName.text.clear()
            } else {
                Toast.makeText(this, "Insira um nome válido", Toast.LENGTH_SHORT).show()
            }
        }

        // Observa lista de carros
        vm.cars.observe(this, Observer { list ->
            adapter.clear()
            adapter.addAll(list.map { it.second })
            adapter.notifyDataSetChanged()
        })

        // Carrega carros
        vm.loadCars(this)
    }
}
