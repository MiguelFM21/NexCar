package com.example.nexcar.auth.admin

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.nexcar.R
import com.example.nexcar.auth.data.model.CarResponse

class CarsAdminAdapter(
    private val onDashboard: (Int) -> Unit,
    private val onRemove:    (Int) -> Unit
) : RecyclerView.Adapter<CarsAdminAdapter.VH>() {

    private var original = listOf<CarResponse>()
    private var filtered = listOf<CarResponse>()

    fun submitList(list: List<CarResponse>) {
        original = list
        filtered = list
        notifyDataSetChanged()
    }

    fun filterByOwner(query: String) {
        filtered = if (query.isBlank()) {
            original
        } else {
            original.filter { it.owner.contains(query, ignoreCase = true) }
        }
        notifyDataSetChanged()
    }

    override fun getItemCount() = filtered.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_car_admin, parent, false)
        return VH(view)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(filtered[position], position)
    }

    inner class VH(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvCarId        = itemView.findViewById<TextView>(R.id.tvCarId)
        private val tvCarOwner     = itemView.findViewById<TextView>(R.id.tvCarOwner)
        private val tvCarName      = itemView.findViewById<TextView>(R.id.tvCarName)
        private val tvCarCreatedAt = itemView.findViewById<TextView>(R.id.tvCarCreatedAt)
        private val btnDash        = itemView.findViewById<Button>(R.id.btnItemDashboard)
        private val btnRemove      = itemView.findViewById<Button>(R.id.btnItemRemove)

        fun bind(car: CarResponse, position: Int) {
            // alterna cor de fundo
            val colorRes = if (position % 2 == 0) R.color.row_even else R.color.row_odd
            itemView.setBackgroundColor(ContextCompat.getColor(itemView.context, colorRes))

            // Preenche campos
            tvCarId.text        = car.id.toString()
            tvCarOwner.text     = car.owner
            tvCarName.text      = car.name

            // formata a data/hora (por ex: 2025-04-24T14:05:31 → 24/04/2025 14:05)
            val parts = car.created_at.split("T")
            val date  = parts.getOrNull(0)?.let {
                // yyyy-MM-dd → dd/MM/yyyy
                val d = it.split("-")
                if (d.size == 3) "${d[2]}/${d[1]}/${d[0]}" else it
            } ?: ""
            val time  = parts.getOrNull(1)?.substringBeforeLast(":") ?: ""
            tvCarCreatedAt.text = "$date  $time"

            // botões
            btnDash.setOnClickListener   { onDashboard(car.id) }
            btnRemove.setOnClickListener { onRemove(car.id) }
        }
    }
}
