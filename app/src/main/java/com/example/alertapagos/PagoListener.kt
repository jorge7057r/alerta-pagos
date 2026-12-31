package com.example.alertapagos

import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.speech.tts.TextToSpeech
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PagoListener : NotificationListenerService(), TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var vozLista = false

    companion object {
        val historial = mutableListOf<String>()
        var onNuevoMensaje: (() -> Unit)? = null

        private const val PROTO = "https"
        private const val PROYECTO = "alerta-pago-e6b63-default-rtdb"
        private const val DOMINIO = "firebaseio"
        private const val EXT = "com"

        val BASE_URL = "$PROTO://$PROYECTO.$DOMINIO.$EXT/negocios"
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

        if (esAppFinanciera && esIngreso) {
            val prefs = getSharedPreferences("alerta_prefs", Context.MODE_PRIVATE)
            val codigoNegocio = prefs.getString("codigo_negocio", "")?.trim()?.uppercase() ?: ""
            val esModoLocal = prefs.getBoolean("modo_local", false)

            if (codigoNegocio.isEmpty() || esModoLocal) return

            val paraLeer = completo.replace("$", " pesos ")
            if (vozLista) {
                tts?.speak(paraLeer, TextToSpeech.QUEUE_FLUSH, null, "pago_id")
            }
            enviarAFirebase(codigoNegocio, paraLeer)
        }
    }

    private fun enviarAFirebase(codigo: String, mensaje: String) {
        Thread {
            try {
                val url = URL("$BASE_URL/$codigo/ultimo_pago.json")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "PUT"
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                conn.doOutput = true

                val json = JSONObject().apply {
                    put("id", System.currentTimeMillis().toString())
                    put("mensaje", mensaje)
                }

                OutputStreamWriter(conn.outputStream, "UTF-8").use {
                    it.write(json.toString())
                    it.flush()
                }
                conn.responseCode
                conn.disconnect()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }.start()
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
