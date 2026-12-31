package com.example.alertapagos

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.text.InputType
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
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
    private lateinit var etCodigo: EditText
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
        val codigoGuardado = prefs.getString("codigo_negocio", "") ?: ""
        ultimoIdLeido = prefs.getString("ultimo_id", "") ?: ""

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 70, 50, 50)
        }

        val titulo = TextView(this).apply {
            text = "Alerta de Pagos Pro v2.0"
            textSize = 22f
            setPadding(0, 0, 0, 15)
        }

        etCodigo = EditText(this).apply {
            hint = "Código del Negocio (Ej: TIENDA01)"
            setText(codigoGuardado)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
        }

        val botonGuardarCodigo = Button(this).apply {
            text = "Guardar Código de Negocio"
            setOnClickListener {
                val limpio = etCodigo.text.toString().trim().uppercase()
                prefs.edit().putString("codigo_negocio", limpio).apply()
                etCodigo.setText(limpio)
                primeraCarga = true
                Toast.makeText(this@MainActivity, "Negocio vinculado: $limpio", Toast.LENGTH_SHORT).show()
                agregarAlHistorial("[Sistema] Negocio configurado: $limpio")
            }
        }

        val botonPermiso = Button(this).apply {
            text = "1. Permiso Notificaciones (Solo Celular Dueño)"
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
            text = "3. Modo Local (Solo Celular del Punto)"
            textSize = 16f
            isChecked = esLocalGuardado
            setPadding(0, 20, 0, 15)
            setOnCheckedChangeListener { _, isChecked ->
                prefs.edit().putBoolean("modo_local", isChecked).apply()
                primeraCarga = true
                if (isChecked) {
                    agregarAlHistorial("[Sistema] Modo Local ACTIVADO.")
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
            text = "Ingresa el código del negocio para comenzar..."
            textSize = 13f
        }

        val scroll = ScrollView(this).apply {
            addView(tvLog)
        }

        layout.addView(titulo)
        layout.addView(etCodigo)
        layout.addView(botonGuardarCodigo)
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
        val prefs = getSharedPreferences("alerta_prefs", Context.MODE_PRIVATE)
        val codigo = prefs.getString("codigo_negocio", "")?.trim()?.uppercase() ?: ""
        if (codigo.isEmpty()) return

        Thread {
            try {
                val url = URL("${PagoListener.BASE_URL}/$codigo.json")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "GET"
                conn.connectTimeout = 2500
                conn.readTimeout = 2500

                if (conn.responseCode == 200) {
                    val respuesta = conn.inputStream.bufferedReader().use { it.readText() }
                    if (respuesta.isNotEmpty() && respuesta != "null") {
                        val root = JSONObject(respuesta)
                        val activo = root.optBoolean("activo", false)

                        if (!activo) {
                            runOnUiThread {
                                tvLog.text = "Servicio suspendido o código ($codigo) no activado. Contacta al administrador."
                            }
                            conn.disconnect()
                            return@Thread
                        }

                        val pagoObj = root.optJSONObject("ultimo_pago")
                        if (pagoObj != null) {
                            val id = pagoObj.optString("id", "")
                            val mensaje = pagoObj.optString("mensaje", "")

                            if (id.isNotEmpty() && id != ultimoIdLeido) {
                                ultimoIdLeido = id
                                prefs.edit().putString("ultimo_id", id).apply()

                                if (!primeraCarga && mensaje.isNotEmpty()) {
                                    runOnUiThread {
                                        agregarAlHistorial("[Pago $codigo] $mensaje")
                                        ttsPrueba?.speak(mensaje, TextToSpeech.QUEUE_FLUSH, null, "remoto_id")
                                    }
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
