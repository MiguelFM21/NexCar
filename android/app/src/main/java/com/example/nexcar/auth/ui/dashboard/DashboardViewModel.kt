package com.example.nexcar.auth.ui.dashboard

import android.content.Context
import androidx.lifecycle.*
import com.example.nexcar.auth.data.ApiService
import com.example.nexcar.auth.data.NetworkClient
import com.example.nexcar.auth.data.model.CarResponse
import com.example.nexcar.utils.AuthToken
import kotlinx.coroutines.launch

class DashboardViewModel : ViewModel() {
    private fun api(context: Context): ApiService =
        NetworkClient.getApiService(context, ApiService::class.java)

    private val _cars = MutableLiveData<List<Pair<Int,String>>>()
    val cars: LiveData<List<Pair<Int,String>>> = _cars

    fun loadCars(context: Context) {
        val token = "Bearer ${AuthToken.get(context)}"
        viewModelScope.launch {
            try {
                val list: List<CarResponse> = api(context).getCars(token)
                // converte de CarResponse para (id, name)
                _cars.value = list.map { it.id to it.name }
            } catch(e: Exception) {
                // aqui podias expor um LiveData<erro> se quiseres
            }
        }
    }

    fun addCar(name: String, context: Context) {
        val token = "Bearer ${AuthToken.get(context)}"
        viewModelScope.launch {
            try {
                api(context).addCar(token, mapOf("name" to name))
                loadCars(context)
            } catch(e: Exception) {
                // idem
            }
        }
    }
}
