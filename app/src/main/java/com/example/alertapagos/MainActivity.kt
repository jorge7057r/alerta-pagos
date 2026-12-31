package com.example.alertapagos

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private var ttsPrueba: TextToSpeech? = null
    private lateinit var tvLog: TextView
    private lateinit var switchLocal: Switch
    private val handler = Handler(Looper.getMainLooper())
    private var ultimoIdLeido = ""
    private var primeraCarga = true

    private val vigilanteFirebase = object : Runnable {
        override fun run() {
            if (switchLocal.isChecked) {
                revisarFirebase()
            }
            handler.postDelayed(this, 3000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        ttsPrueba = TextToSpeech(this, this)

        val prefs = getSharedPreferences("alerta_prefs", Context.MODE_PRIVATE)
        val esLocalGuardado = prefs.getBoolean("modo_local", false)
        ultimoIdLeido = prefs.getString("ultimo_id", "") ?: ""

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 80, 50, 50)
        }

        val titulo = TextView(this).apply {
            text = "Alerta de Pagos v1.2"
            textSize = 22f
            setPadding(0, 0, 0, 20)
        }

        val botonPermiso = Button(this).apply {
            text = "1. Activar Permiso de Notificaciones (Solo Jefe)"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        }

        val botonVoz = Button(this).apply {
            text = "2. Probar Voz en Pesos"
            setOnClickListener {
                ttsPrueba?.speak("Recibiste diez mil pesos por Nequi", TextToSpeech.QUEUE_FLUSH, null, "test")
            }
        }

        switchLocal = Switch(this).apply {
            text = "3. Modo Local (Recibir alertas de Nequi a distancia)"
            textSize = 16f
            isChecked = esLocalGuardado
            setPadding(0, 30, 0, 20)
            setOnCheckedChangeListener { _, isChecked ->
                prefs.edit().putBoolean("modo_local", isChecked).apply()
                primeraCarga = true
                if (isChecked) {
                    agregarAlHistorial("[Sistema] Modo Local ACTIVADO. Esperando pagos a distancia...")
                } else {
                    agregarAlHistorial("[Sistema] Modo Local DESACTIVADO.")
                }
            }
        }

        val subtitulo = TextView(this).apply {
            text = "\nÚltimos movimientos:"
            textSize = 16f
            setPadding(0, 10, 0, 10)
        }

        tvLog = TextView(this).apply {
            text = "Esperando notificaciones o pagos remotos..."
            textSize = 13f
        }

        val scroll = ScrollView(this).apply {
            addView(tvLog)
        }

        layout.addView(titulo)
        layout.addView(botonPermiso)
        layout.addView(botonVoz)
        layout.addView(switchLocal)
        layout.addView(subtitulo)
        layout.addView(scroll)
        setContentView(layout)

        PagoListener.onNuevoMensaje = {
            runOnUiThread { actualizarLog() }
        }

        handler.post(vigilanteFirebase)
    }

    private fun revisarFirebase() {
        Thread {
            try {
                val url = URL(PagoListener.FIREBASE_URL)
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "GET"
                conn.connectTimeout = 2500
                conn.readTimeout = 2500

                if (conn.responseCode == 200) {
                    val respuesta = conn.inputStream.bufferedReader().use { it.readText() }
                    if (respuesta.isNotEmpty() && respuesta != "null") {
                        val json = JSONObject(respuesta)
                        val id = json.optString("id", "")
                        val mensaje = json.optString("mensaje", "")

                        if (id.isNotEmpty() && id != ultimoIdLeido) {
                            ultimoIdLeido = id
                            getSharedPreferences("alerta_prefs", Context.MODE_PRIVATE)
                                .edit().putString("ultimo_id", id).apply()

                            if (!primeraCarga && mensaje.isNotEmpty()) {
                                runOnUiThread {
                                    agregarAlHistorial("[Pago Remoto] $mensaje")
                                    ttsPrueba?.speak(mensaje, TextToSpeech.QUEUE_FLUSH, null, "remoto_id")
                                }
                            }
                        }
                        primeraCarga = false
                    } else {
                        primeraCarga = false
                    }
                }
                conn.disconnect()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }.start()
    }

    private fun agregarAlHistorial(texto: String) {
        val hora = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        PagoListener.historial.add(0, "[$hora] $texto")
        if (PagoListener.historial.size > 15) {
            PagoListener.historial.removeAt(PagoListener.historial.lastIndex)
        }
        actualizarLog()
    }

    override fun onResume() {
        super.onResume()
        actualizarLog()
    }

    private fun actualizarLog() {
        if (PagoListener.historial.isNotEmpty()) {
            tvLog.text = PagoListener.historial.joinToString("\n\n----------------\n\n")
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            ttsPrueba?.setLanguage(Locale("es", "CO"))
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(vigilanteFirebase)
        ttsPrueba?.stop()
        ttsPrueba?.shutdown()
        super.onDestroy()
    }
}

