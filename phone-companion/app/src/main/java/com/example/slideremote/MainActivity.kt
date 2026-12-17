package com.example.slideremote

import android.app.Activity
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.garmin.android.connectiq.ConnectIQ
import com.garmin.android.connectiq.IQApp
import com.garmin.android.connectiq.IQDevice
import com.garmin.android.connectiq.exception.InvalidStateException
import com.garmin.android.connectiq.exception.ServiceUnavailableException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Companion app: receives "next" / "prev" / "first" / "last" / "exit" /
 * "volup" / "voldown" messages from the SlideRemote watch app (through Garmin Connect Mobile)
 * and forwards each one to the relay running on the PC over HTTP.
 *
 * Keep this app open in the foreground while presenting: the screen is
 * kept on, so Android does not suspend it and drop the watch link.
 *
 * WATCH_APP_ID must equal the `id` in watch-app/manifest.xml exactly.
 */
class MainActivity : Activity() {

    companion object {
        private const val TAG = "SlideRemote"
        private const val WATCH_APP_ID = "c8a9d4bd586856f61fa445537c581a31"
        private const val RELAY_PORT = 8765
        private const val PREFS = "slideremote_prefs"
        private const val KEY_PC_IP = "pc_ip"
        private val VALID_ACTIONS = setOf("next", "prev", "first", "last", "exit", "volup", "voldown")
    }

    private var connectIQ: ConnectIQ? = null
    private val worker = Executors.newSingleThreadExecutor()

    private lateinit var watchStatus: TextView
    private lateinit var lastMessage: TextView
    private lateinit var pcStatus: TextView
    private lateinit var ipInput: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        buildUi()
        ipInput.setText(getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_PC_IP, ""))
        initSdk()
    }

    // ---------------------------------------------------------------- SDK

    private val sdkListener = object : ConnectIQ.ConnectIQListener {
        override fun onInitializeError(errStatus: ConnectIQ.IQSdkErrorStatus) {
            setWatchStatus("Error al iniciar el SDK de Garmin: ${errStatus.name}", Level.ERROR)
        }

        override fun onSdkReady() {
            registerWithWatches()
        }

        override fun onSdkShutDown() {
            setWatchStatus("SDK de Garmin detenido", Level.ERROR)
        }
    }

    private fun initSdk() {
        setWatchStatus("Iniciando SDK de Garmin...", Level.WARN)
        val ciq = ConnectIQ.getInstance(this, ConnectIQ.IQConnectType.WIRELESS)
        connectIQ = ciq
        ciq.initialize(this, true, sdkListener)
    }

    private fun registerWithWatches() {
        val ciq = connectIQ ?: return
        val devices: List<IQDevice> = try {
            ciq.knownDevices ?: emptyList()
        } catch (e: InvalidStateException) {
            emptyList()
        } catch (e: ServiceUnavailableException) {
            setWatchStatus("Garmin Connect no está disponible. Instálalo o actualízalo.", Level.ERROR)
            return
        }

        if (devices.isEmpty()) {
            setWatchStatus("No hay ningún reloj vinculado en Garmin Connect.", Level.ERROR)
            return
        }

        val names = StringBuilder()
        var connected = false
        var failed = false
        for (device in devices) {
            try {
                val app = IQApp(WATCH_APP_ID)
                ciq.unregisterForApplicationEvents(device, app)
                ciq.registerForAppEvents(device, app) { _, _, message, _ ->
                    handleWatchMessage(message)
                }
                val status = ciq.getDeviceStatus(device)
                if (status == IQDevice.IQDeviceStatus.CONNECTED) connected = true
                val label = when (status) {
                    IQDevice.IQDeviceStatus.CONNECTED -> "Conectado"
                    IQDevice.IQDeviceStatus.NOT_CONNECTED -> "No conectado"
                    IQDevice.IQDeviceStatus.NOT_PAIRED -> "No vinculado"
                    else -> "Estado desconocido"
                }
                names.append("${device.friendlyName}: $label\n")
            } catch (e: Exception) {
                // InvalidStateException / ServiceUnavailableException from the SDK.
                failed = true
                names.append("${device.friendlyName}: error del SDK (${e.javaClass.simpleName})\n")
            }
        }
        val level = when {
            connected -> Level.OK
            failed -> Level.ERROR
            else -> Level.WARN
        }
        setWatchStatus("Reloj: ${names.toString().trim()}", level)
    }

    // ----------------------------------------------------------- messages

    /** The watch sends {"action" => "next", "ts" => 123}; be lenient about the shape. */
    private fun handleWatchMessage(message: List<Any?>?) {
        val action = extractAction(message)
        if (action == null) {
            Log.w(TAG, "watch message has no recognizable action: $message")
            runOnUiThread { lastMessage.text = "Mensaje no reconocido: $message" }
            return
        }
        runOnUiThread { lastMessage.text = "Último del reloj: $action" }
        sendToPc(action)
    }

    private fun extractAction(message: List<Any?>?): String? {
        if (message == null) return null
        for (item in message) {
            when (item) {
                is Map<*, *> -> (item["action"] as? String)?.let { if (it in VALID_ACTIONS) return it }
                is String -> if (item in VALID_ACTIONS) return item
            }
        }
        // Fallback: a Map rendered as text, e.g. "{action=next, ts=123}".
        val found = Regex("action=([a-z]+)").find(message.toString())?.groupValues?.get(1)
        return found?.takeIf { it in VALID_ACTIONS }
    }

    // ----------------------------------------------------------- PC relay

    private fun sendToPc(action: String) {
        val ip = ipInput.text.toString().trim()
        if (ip.isEmpty()) {
            setPcStatus("Falta la dirección IP del PC", Level.WARN)
            return
        }
        worker.execute {
            val started = System.currentTimeMillis()
            try {
                val conn = URL("http://$ip:$RELAY_PORT/command").openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.connectTimeout = 2000
                conn.readTimeout = 2000
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write("""{"action":"$action"}""".toByteArray()) }
                val code = conn.responseCode
                conn.disconnect()
                val ms = System.currentTimeMillis() - started
                if (code == 200) setPcStatus("PC: $action enviado ($ms ms)", Level.OK)
                else setPcStatus("El PC respondió HTTP $code", Level.ERROR)
            } catch (e: Exception) {
                Log.w(TAG, "failed to send to PC", e)
                setPcStatus("No se pudo conectar con el PC ($ip): ${e.javaClass.simpleName}", Level.ERROR)
            }
        }
    }

    // ----------------------------------------------------------------- UI

    private enum class Level(val color: Int) {
        OK(0xFF2E9E5B.toInt()), WARN(0xFFF08C00.toInt()), ERROR(0xFFD93025.toInt())
    }

    /** "● text" with a coloured dot: green = OK, orange = waiting, red = error. */
    private fun withDot(text: String, level: Level): CharSequence {
        val s = android.text.SpannableString("● $text")
        s.setSpan(
            android.text.style.ForegroundColorSpan(level.color), 0, 1,
            android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )
        return s
    }

    private fun setWatchStatus(text: String, level: Level = Level.WARN) =
        runOnUiThread { watchStatus.text = withDot(text, level) }

    private fun setPcStatus(text: String, level: Level = Level.WARN) =
        runOnUiThread { pcStatus.text = withDot(text, level) }

    private fun buildUi() {
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val pad = dp(16)

        fun bg(color: Int, radius: Int = 16) = android.graphics.drawable.GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }
        fun card() = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = bg(0xFFF2F4F7.toInt())
            setPadding(pad, pad, pad, pad)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        fun title(t: String) = TextView(this).apply {
            text = t
            textSize = 13f
            setTextColor(0xFF5B6573.toInt())
            setPadding(0, 0, 0, dp(6))
        }
        fun body(t: String) = TextView(this).apply {
            text = t
            textSize = 16f
            setTextColor(0xFF1B1F24.toInt())
            setPadding(0, dp(2), 0, dp(2))
        }
        fun bigButton(label: String, color: Int, onClick: () -> Unit) = Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 17f
            setTextColor(0xFFFFFFFF.toInt())
            background = bg(color, 14)
            minimumHeight = dp(56)
            setOnClickListener { onClick() }
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
            setBackgroundColor(0xFFFFFFFF.toInt())
        }

        root.addView(TextView(this).apply {
            text = "Slide Remote"
            textSize = 24f
            setTextColor(0xFF1B1F24.toInt())
            setPadding(0, 0, 0, dp(12))
        })

        // Status card
        watchStatus = body("")
        lastMessage = body("Último del reloj: (nada todavía)")
        pcStatus = body("")
        watchStatus.text = withDot("Reloj: buscando...", Level.WARN)
        pcStatus.text = withDot("PC: sin enviar nada todavía", Level.WARN)
        root.addView(card().apply {
            addView(title("ESTADO"))
            addView(watchStatus); addView(lastMessage); addView(pcStatus)
        })

        // PC address card
        ipInput = EditText(this).apply {
            hint = "192.168.1.xx (IP del PC)"
            setSingleLine()
            // Explicit colours: the theme's default text colour is white,
            // which is unreadable on the light card.
            setTextColor(0xFF1B1F24.toInt())
            setHintTextColor(0xFF8A94A3.toInt())
        }
        val save = bigButton("Guardar IP", 0xFF2E6BE6.toInt()) {
            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putString(KEY_PC_IP, ipInput.text.toString().trim()).apply()
            setPcStatus("IP guardada", Level.OK)
        }
        root.addView(card().apply {
            addView(title("DIRECCIÓN DEL PC (relay, puerto $RELAY_PORT)"))
            addView(ipInput)
            addView(save, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) })
        })

        // Test card
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val half = { left: Boolean ->
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                if (left) marginEnd = dp(6) else marginStart = dp(6)
            }
        }
        row.addView(bigButton("Anterior", 0xFF5B6573.toInt()) { sendToPc("prev") }, half(true))
        row.addView(bigButton("Siguiente", 0xFF2E6BE6.toInt()) { sendToPc("next") }, half(false))
        root.addView(card().apply {
            addView(title("PRUEBA MÓVIL → PC (sin el reloj)"))
            addView(row)
        })

        root.addView(bigButton("Buscar el reloj de nuevo", 0xFF3A8F5C.toInt()) { registerWithWatches() })

        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onDestroy() {
        try {
            connectIQ?.unregisterAllForEvents()
            connectIQ?.shutdown(this)
        } catch (_: InvalidStateException) {
            // SDK was already shut down.
        }
        worker.shutdown()
        super.onDestroy()
    }
}
