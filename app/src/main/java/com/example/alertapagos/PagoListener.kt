package com.example.alertapagos

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.speech.tts.TextToSpeech
import java.util.Locale

class PagoListener : NotificationListenerService(), TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null

    override fun onCreate() {
        super.onCreate()
        tts = TextToSpeech(this, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale("es", "CO")
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val paquete = sbn.packageName
        if (paquete == "com.nequi.MobileApp" || paquete == "com.davivienda.daviplataapp") {
            val extras = sbn.notification.extras
            val titulo = extras.getString("android.title") ?: ""
            val texto = extras.getCharSequence("android.text")?.toString() ?: ""
            val mensajeCompleto = "$titulo $texto"

            if (mensajeCompleto.contains("envió", ignoreCase = true) ||
                mensajeCompleto.contains("recibiste", ignoreCase = true) ||
                mensajeCompleto.contains("plata", ignoreCase = true)) {

                val mensajeEnPesos = mensajeCompleto.replace("$", " pesos ")
                tts?.speak(mensajeEnPesos, TextToSpeech.QUEUE_FLUSH, null, null)
            }
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
