package com.example.alertapagos

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.speech.tts.TextToSpeech
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PagoListener : NotificationListenerService(), TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var vozLista = false

    companion object {
        val historial = mutableListOf<String>()
        var onNuevoMensaje: (() -> Unit)? = null
    }

    override fun onCreate() {
        super.onCreate()
        tts = TextToSpeech(this, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val res = tts?.setLanguage(Locale("es", "CO"))
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.setLanguage(Locale("es", "ES"))
            }
            vozLista = true
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val paquete = sbn.packageName ?: return
        val extras = sbn.notification.extras
        val titulo = extras.getString("android.title") ?: ""
        val texto = extras.getCharSequence("android.text")?.toString() ?: ""
        val completo = "$titulo $texto".trim()

        if (completo.isEmpty()) return

        val hora = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        historial.add(0, "[$hora] ($paquete)\n$completo")
        if (historial.size > 15) historial.removeAt(historial.lastIndex)
        onNuevoMensaje?.invoke()

        val esAppFinanciera = paquete.contains("nequi", true) ||
                paquete.contains("daviplata", true) ||
                paquete.contains("bancolombia", true) ||
                paquete.contains("davivienda", true)

        val esIngreso = completo.contains("recibiste", true) ||
                completo.contains("envió", true) ||
                completo.contains("plata", true) ||
                completo.contains("transferencia", true) ||
                completo.contains("abono", true)

        if (esAppFinanciera && esIngreso && vozLista) {
            val paraLeer = completo.replace("$", " pesos ")
            tts?.speak(paraLeer, TextToSpeech.QUEUE_FLUSH, null, "pago_id")
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
