package com.example.alertapagos

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.util.Locale

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private var ttsPrueba: TextToSpeech? = null
    private lateinit var tvLog: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ttsPrueba = TextToSpeech(this, this)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 80, 50, 50)
        }

        val titulo = TextView(this).apply {
            text = "Alerta de Pagos v1.1"
            textSize = 22f
            setPadding(0, 0, 0, 20)
        }

        val botonPermiso = Button(this).apply {
            text = "1. Activar Permiso de Notificaciones"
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

        val subtitulo = TextView(this).apply {
            text = "\nÚltimas notificaciones detectadas:"
            textSize = 16f
            setPadding(0, 20, 0, 10)
        }

        tvLog = TextView(this).apply {
            text = "Esperando notificaciones..."
            textSize = 13f
        }

        val scroll = ScrollView(this).apply {
            addView(tvLog)
        }

        layout.addView(titulo)
        layout.addView(botonPermiso)
        layout.addView(botonVoz)
        layout.addView(subtitulo)
        layout.addView(scroll)
        setContentView(layout)

        PagoListener.onNuevoMensaje = {
            runOnUiThread { actualizarLog() }
        }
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
        ttsPrueba?.stop()
        ttsPrueba?.shutdown()
        super.onDestroy()
    }
}
