package com.example.nexcar.auth.ui.dashboard

import android.Manifest
import android.app.DatePickerDialog
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.MenuItem
import android.view.View
import android.widget.Button
import android.widget.DatePicker
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.nexcar.R
import com.example.nexcar.auth.data.ApiService
import com.example.nexcar.auth.data.NetworkClient
import com.example.nexcar.auth.data.model.SensorData
import com.example.nexcar.utils.AuthToken
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.github.mikephil.charting.listener.OnChartValueSelectedListener
import com.github.mikephil.charting.highlight.Highlight
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButtonToggleGroup
import io.socket.client.IO
import io.socket.client.Socket
import io.socket.emitter.Emitter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.time.OffsetDateTime
import java.util.*

class CarDashboardActivity : AppCompatActivity() {

    companion object {
        private const val TAG = "CarDashboardActivity"
        private const val CHANNEL_ID = "sensor_events_channel"
        private const val REQUEST_NOTIF = 1001
        private const val SOCKET_URL = "https://api.teu-dominio.com"
    }

    // evita duplicar notificações
    private var lastFireTime = 0L
    private var lastCollisionTime = 0L
    private var lastRainTime = 0L
    private var lastMovementTime = 0L

    private lateinit var socket: Socket
    private var currentPeriod: Period = Period.Last30Days

    private val api by lazy { NetworkClient.getApiService(this, ApiService::class.java) }
    private val dateFmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())

    private lateinit var token: String
    private var carId: Int = -1

    // Views
    private lateinit var tvTitle: TextView
    private lateinit var chartTemp: LineChart
    private lateinit var chartHumidity: LineChart
    private lateinit var chartDistance: LineChart
    private lateinit var periodToggle: MaterialButtonToggleGroup
    private lateinit var llCustom: LinearLayout
    private lateinit var btnStart: Button
    private lateinit var btnEnd: Button
    private lateinit var cardFire: View
    private lateinit var cardCollision: View
    private lateinit var cardRain: View
    private lateinit var cardMovement: View

    // “Último:” timestamps
    private lateinit var tvTempLast: TextView
    private lateinit var tvHumLast: TextView
    private lateinit var tvDistLast: TextView

    // DataSets e labels X
    private lateinit var tempSet: LineDataSet
    private lateinit var humSet: LineDataSet
    private lateinit var distSet: LineDataSet
    private val xLabels = mutableListOf<String>()

    // Dados brutos e filtrados
    private val rawData = mutableListOf<SensorData>()
    private val filteredData = mutableListOf<SensorData>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dashboard_carro)

        // Permissão de notificação (Android 13+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIF)
        }
        createNotificationChannel()

        // Toolbar e seta “up”
        val toolbar = findViewById<MaterialToolbar>(R.id.topAppBar)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        toolbar.navigationIcon
            ?.setTint(ContextCompat.getColor(this, R.color.primaryBlue))

        // Bind de views
        tvTitle       = findViewById(R.id.tv_car_title)
        chartTemp     = findViewById(R.id.chart_temp)
        chartHumidity = findViewById(R.id.chart_humidity)
        chartDistance = findViewById(R.id.chart_distance)
        periodToggle  = findViewById(R.id.periodToggle)
        llCustom      = findViewById(R.id.ll_custom_dates)
        btnStart      = findViewById(R.id.btn_start_date)
        btnEnd        = findViewById(R.id.btn_end_date)
        cardFire      = findViewById(R.id.card_fire)
        cardCollision = findViewById(R.id.card_collision)
        cardRain      = findViewById(R.id.card_rain)
        cardMovement  = findViewById(R.id.card_movement)
        tvTempLast    = findViewById(R.id.tv_temp_last)
        tvHumLast     = findViewById(R.id.tv_hum_last)
        tvDistLast    = findViewById(R.id.tv_dist_last)

        // Token e carro
        token = "Bearer ${AuthToken.get(this)}"
        carId = intent.getIntExtra("car_id", -1)
        tvTitle.text = getString(R.string.dashboard_title,
            intent.getStringExtra("car_name") ?: "—")
        if (carId < 0) {
            Toast.makeText(this, R.string.error_invalid_car_id,
                Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        // Setup inicial
        initCharts()
        setupPeriodToggle()
        setupCustomPickers()
        initSocket()
        fetchAndRender()
    }

    override fun onResume() {
        super.onResume()
        // garante que, ao voltar à tela, puxamos dados frescos
        fetchAndRender()
    }

    override fun onDestroy() {
        super.onDestroy()
        socket.off("sensor_update", onSensorUpdate)
        socket.disconnect()
    }

    /** Trata clique na seta “up” */
    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            android.R.id.home -> { finish(); true }
            else -> super.onOptionsItemSelected(item)
        }
    }

    /** Cria canal de notificações (Android O+) */
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val chan = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = getString(R.string.channel_description)
            }
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                .createNotificationChannel(chan)
        }
    }

    /** Exibe notificação local */
    private fun showLocalNotification(title: String, message: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) return

        NotificationManagerCompat.from(this)
            .notify(
                (System.currentTimeMillis() % 10000).toInt(),
                NotificationCompat.Builder(this, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_dialog_alert)
                    .setContentTitle(title)
                    .setContentText(message)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setAutoCancel(true)
                    .build()
            )
    }

    /** Configura toggle de períodos */
    private fun setupPeriodToggle() {
        periodToggle.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            when (checkedId) {
                R.id.btn_today   -> { llCustom.visibility = View.GONE; currentPeriod = Period.Today }
                R.id.btn_7days   -> { llCustom.visibility = View.GONE; currentPeriod = Period.Last7Days }
                R.id.btn_30days  -> { llCustom.visibility = View.GONE; currentPeriod = Period.Last30Days }
                R.id.btn_custom  -> { llCustom.visibility = View.VISIBLE }
            }
            applyFilterAndRender()
        }
        periodToggle.check(R.id.btn_30days)
    }

    /** Configura pickers customizados */
    private fun setupCustomPickers() {
        btnStart.setOnClickListener {
            pickDate { d -> btnStart.text = dateFmt.format(d); tryCustomLoad() }
        }
        btnEnd.setOnClickListener {
            pickDate { d -> btnEnd.text = dateFmt.format(d); tryCustomLoad() }
        }
    }

    /** Inicializa Socket.IO e subscreve à sala do carro */
    private fun initSocket() {
        val opts = IO.Options().apply {
            query = "token=${AuthToken.get(this@CarDashboardActivity)}"
        }
        socket = IO.socket(SOCKET_URL, opts)

        socket.on(Socket.EVENT_CONNECT) {
            Log.i(TAG, "Socket conectado")
            // subscreve ao canal específico deste carro
            socket.emit("subscribe_car", carId)
        }
        socket.on(Socket.EVENT_CONNECT_ERROR) { Log.e(TAG, "Erro de conexão") }
        socket.on("sensor_update", onSensorUpdate)
        socket.connect()
    }

    /** Listener para dados em tempo real */
    private val onSensorUpdate = Emitter.Listener { args ->
        if (args.isEmpty()) return@Listener
        val j = args[0] as JSONObject
        if (j.getInt("car_id") != carId) return@Listener

        val up = SensorData(
            j.getString("time"),
            j.getDouble("temperature").toFloat(),
            j.getDouble("humidity").toFloat(),
            j.getDouble("distance").toFloat(),
            j.getInt("fire"),
            j.getInt("colisao"),
            j.getInt("rain"),
            j.getInt("movement")
        )
        runOnUiThread {
            rawData.add(up)
            val ts = parseIso(up.time)
            val lbl = dateFmt.format(Date(ts))
            if (isInCurrentPeriod(ts)) {
                filteredData.add(up)
                addEntry(tempSet, chartTemp, up.temperature, lbl)
                addEntry(humSet, chartHumidity, up.humidity, lbl)
                addEntry(distSet, chartDistance, up.distance, lbl)
                renderEvents()
            }
            maybeNotify(up, ts, lbl)
        }
    }

    /** procura histórico e renderiza */
    private fun fetchAndRender() {
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching { api.getSensorData(token, carId, 1, 50) }
                .onSuccess { list ->
                    rawData.clear()
                    rawData.addAll(list)
                    withContext(Dispatchers.Main) { applyFilterAndRender() }
                }
                .onFailure { Log.e(TAG, "Erro fetch: ${it.message}") }
        }
    }

    /** Aplica filtro, redesenha charts e atualiza timestamps */
    private fun applyFilterAndRender() {
        filteredData.clear()
        xLabels.clear()
        tempSet.clear()
        humSet.clear()
        distSet.clear()

        rawData.sortedBy { parseIso(it.time) }
            .filter { isInCurrentPeriod(parseIso(it.time)) }
            .forEach {
                val lbl = dateFmt.format(Date(parseIso(it.time)))
                addEntry(tempSet, chartTemp, it.temperature, lbl)
                addEntry(humSet, chartHumidity, it.humidity, lbl)
                addEntry(distSet, chartDistance, it.distance, lbl)
                filteredData.add(it)
            }

        listOf(chartTemp, chartHumidity, chartDistance).forEach {
            it.data.notifyDataChanged()
            it.notifyDataSetChanged()
            it.invalidate()
        }

        fun lastTsOf(list: List<SensorData>) =
            list.lastOrNull()?.let { dateFmt.format(Date(parseIso(it.time))) } ?: "--:--"

        tvTempLast.text = "Último: ${lastTsOf(filteredData)}"
        tvHumLast.text  = "Último: ${lastTsOf(filteredData)}"
        tvDistLast.text = "Último: ${lastTsOf(filteredData)}"

        renderEvents()
    }

    /** Inicializa e estiliza charts + listener de toque */
    private fun initCharts() {
        fun newSet() = LineDataSet(null, "").apply {
            mode = LineDataSet.Mode.CUBIC_BEZIER
            setDrawCircles(false)
            lineWidth = 2f
            color = ContextCompat.getColor(this@CarDashboardActivity, R.color.primaryBlue)
            setDrawValues(false)
        }
        tempSet = newSet()
        humSet  = newSet()
        distSet = newSet()

        chartTemp.data     = LineData(tempSet)
        chartHumidity.data = LineData(humSet)
        chartDistance.data = LineData(distSet)

        listOf(chartTemp, chartHumidity, chartDistance).forEach { c ->
            c.setBackgroundColor(ContextCompat.getColor(this, R.color.backgroundLight))
            c.description.isEnabled  = false
            c.legend.isEnabled       = false
            c.axisRight.isEnabled    = false
            c.xAxis.apply {
                position           = XAxis.XAxisPosition.BOTTOM
                granularity        = 1f
                labelRotationAngle = -45f
                valueFormatter     = IndexAxisValueFormatter(xLabels)
            }
            c.invalidate()
        }

        listOf(
            chartTemp to "Temperatura",
            chartHumidity to "Humidade",
            chartDistance to "Distância"
        ).forEach { (chart, label) ->
            chart.setOnChartValueSelectedListener(object : OnChartValueSelectedListener {
                override fun onValueSelected(e: Entry?, h: Highlight?) {
                    if (filteredData.isEmpty()) return
                    val vals = when (label) {
                        "Humidade"    -> filteredData.map { it.humidity.toDouble() }
                        "Temperatura" -> filteredData.map { it.temperature.toDouble() }
                        else          -> filteredData.map { it.distance.toDouble() }
                    }
                    showStatsDialog(
                        label,
                        vals.average(),
                        vals.minOrNull() ?: 0.0,
                        vals.maxOrNull() ?: 0.0,
                        vals.size
                    )
                }
                override fun onNothingSelected() {}
            })
        }
    }

    /** Adiciona ponto ao gráfico */
    private fun addEntry(
        set: LineDataSet,
        chart: LineChart,
        value: Float,
        label: String
    ) {
        set.addEntry(Entry(set.entryCount.toFloat(), value))
        xLabels.add(label)
        chart.data.notifyDataChanged()
        chart.notifyDataSetChanged()
        chart.invalidate()
    }

    /** Mostra dialog de estatísticas */
    private fun showStatsDialog(
        title: String,
        mean: Double,
        min: Double,
        max: Double,
        count: Int
    ) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(
                "Média: ${"%.2f".format(mean)}\n" +
                        "Mínimo: ${"%.2f".format(min)}\n" +
                        "Máximo: ${"%.2f".format(max)}\n" +
                        "Registros: $count"
            )
            .setPositiveButton("OK", null)
            .show()
    }

    /** Atualiza event cards */
    private fun renderEvents() {
        bindEvent(cardFire,      R.string.event_fire,      filteredData.filter { it.fire == 1 })
        bindEvent(cardCollision, R.string.event_collision, filteredData.filter { it.colisao == 1 })
        bindEvent(cardRain,      R.string.event_rain,      filteredData.filter { it.rain == 1 })
        bindEvent(cardMovement,  R.string.event_move,      filteredData.filter { it.movement == 1 })
    }

    /** Preenche um card de evento */
    private fun bindEvent(view: View, @StringRes titleRes: Int, list: List<SensorData>) {
        view.findViewById<TextView>(R.id.tv_event_title).text = getString(titleRes)
        view.findViewById<TextView>(R.id.tv_event_total)
            .text = getString(R.string.event_total, list.size)
        list.maxByOrNull { parseIso(it.time) }?.let {
            view.findViewById<TextView>(R.id.tv_event_last)
                .text = getString(R.string.event_last,
                dateFmt.format(Date(parseIso(it.time))))
        }
    }

    /** Dispara notificações de eventos */
    private fun maybeNotify(upd: SensorData, ts: Long, stamp: String) {
        if (upd.fire     == 1 && ts > lastFireTime)     { showLocalNotification(getString(R.string.event_fire),      stamp); lastFireTime     = ts }
        if (upd.colisao  == 1 && ts > lastCollisionTime){ showLocalNotification(getString(R.string.event_collision), stamp); lastCollisionTime = ts }
        if (upd.rain     == 1 && ts > lastRainTime)     { showLocalNotification(getString(R.string.event_rain),      stamp); lastRainTime     = ts }
        if (upd.movement == 1 && ts > lastMovementTime) { showLocalNotification(getString(R.string.event_move),      stamp); lastMovementTime = ts }
    }

    /** Confere se timestamp está no período corrente */
    private fun isInCurrentPeriod(ts: Long): Boolean {
        val now   = System.currentTimeMillis()
        val start = when (val p = currentPeriod) {
            Period.Today     -> Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
            }.timeInMillis
            Period.Last7Days -> now - 7 * 86_400_000L
            Period.Last30Days-> now - 30 * 86_400_000L
            is Period.Custom -> p.start
        }
        return ts in start..now
    }

    /** Tenta carregar período  */
    private fun tryCustomLoad() {
        val s = btnStart.text.toString()
        val e = btnEnd.text.toString()
        if (!s.contains("--") && !e.contains("--")) {
            currentPeriod = Period.Custom(
                dateFmt.parse(s)!!.time,
                dateFmt.parse(e)!!.time
            )
            applyFilterAndRender()
        }
    }

    /** Converte ISO8601 → epoch ms */
    private fun parseIso(iso: String): Long = try {
        OffsetDateTime.parse(iso).toInstant().toEpochMilli()
    } catch (ex: Exception) {
        java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .parse(iso.substring(0, 19))!!.time
    }

    /** Exibe DatePicker e retorna data via callback */
    private fun pickDate(cb: (Date) -> Unit) {
        val c = Calendar.getInstance()
        DatePickerDialog(
            this,
            { _: DatePicker, y, m, d ->
                Calendar.getInstance().apply { set(y, m, d) }.time.let(cb)
            },
            c.get(Calendar.YEAR),
            c.get(Calendar.MONTH),
            c.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    sealed class Period {
        object Today     : Period()
        object Last7Days : Period()
        object Last30Days: Period()
        data class Custom(val start: Long, val end: Long) : Period()
    }
}
