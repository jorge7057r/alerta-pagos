package com.example.alertapagos

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(60, 120, 60, 60)
        }

        val titulo = TextView(this).apply {
            text = "Alerta de Pagos Activa"
            textSize = 24f
            setPadding(0, 0, 0, 30)
        }

        val instrucciones = TextView(this).apply {
            text = "1. Toca el botón de abajo.\n2. Busca 'Alerta Pagos' o 'Lector de Pagos'.\n3. Activa el interruptor para escuchar transferencias de Nequi y DaviPlata."
            textSize = 16f
            setPadding(0, 0, 0, 50)
        }

        val botonPermiso = Button(this).apply {
            text = "Activar Permiso de Notificaciones"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        }

        layout.addView(titulo)
        layout.addView(instrucciones)
        layout.addView(botonPermiso)
        setContentView(layout)
    }
}
