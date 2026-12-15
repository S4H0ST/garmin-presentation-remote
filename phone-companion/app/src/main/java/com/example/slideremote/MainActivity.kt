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
 * Companion app: receives "next" / "prev" / "first" / "last" / "exit"
 * messages from the SlideRemote watch app (through Garmin Connect Mobile)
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
        private val VALID_ACTIONS = setOf("next", "prev", "first", "last", "exit")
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
            setWatchStatus("Garmin SDK initialization error: ${errStatus.name}")
        }

        override fun onSdkReady() {
            registerWithWatches()
        }

        override fun onSdkShutDown() {
            setWatchStatus("Garmin SDK shut down")
        }
    }

    private fun initSdk() {
        setWatchStatus("Starting Garmin SDK...")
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
            setWatchStatus("Garmin Connect Mobile is unavailable. Install or update it.")
            return
        }

        if (devices.isEmpty()) {
            setWatchStatus("No watch is paired in Garmin Connect Mobile.")
            return
        }

        val names = StringBuilder()
        for (device in devices) {
            try {
                val app = IQApp(WATCH_APP_ID)
                ciq.unregisterForApplicationEvents(device, app)
                ciq.registerForAppEvents(device, app) { _, _, message, _ ->
                    handleWatchMessage(message)
                }
                val status = ciq.getDeviceStatus(device)
                names.append("${device.friendlyName}: ${status?.name ?: "?"}\n")
            } catch (e: Exception) {
                // InvalidStateException / ServiceUnavailableException from the SDK.
                names.append("${device.friendlyName}: SDK error (${e.javaClass.simpleName})\n")
            }
        }
        setWatchStatus("Listening to:\n$names".trim())
    }

    // ----------------------------------------------------------- messages

    /** The watch sends {"action" => "next", "ts" => 123}; be lenient about the shape. */
    private fun handleWatchMessage(message: List<Any?>?) {
        val action = extractAction(message)
        if (action == null) {
            Log.w(TAG, "watch message has no recognizable action: $message")
            runOnUiThread { lastMessage.text = "Unrecognized message: $message" }
            return
        }
        runOnUiThread { lastMessage.text = "Last from watch: $action" }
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
            setPcStatus("PC IP address missing")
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
                setPcStatus(if (code == 200) "PC: $action OK ($ms ms)" else "PC replied HTTP $code")
            } catch (e: Exception) {
                Log.w(TAG, "failed to send to PC", e)
                setPcStatus("Could not reach PC ($ip): ${e.javaClass.simpleName}")
            }
        }
    }

    // ----------------------------------------------------------------- UI

    private fun setWatchStatus(text: String) = runOnUiThread { watchStatus.text = text }
    private fun setPcStatus(text: String) = runOnUiThread { pcStatus.text = text }

    private fun buildUi() {
        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
        }

        watchStatus = TextView(this).apply { text = "Watch: ..." }
        lastMessage = TextView(this).apply { text = "Last from watch: (nothing yet)" }
        pcStatus = TextView(this).apply { text = "PC: (nothing sent)" }

        val ipLabel = TextView(this).apply { text = "PC IP address (relay, port $RELAY_PORT):" }
        ipInput = EditText(this).apply { hint = "192.168.1.xx" }
        val save = Button(this).apply {
            text = "Save IP"
            setOnClickListener {
                getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                    .putString(KEY_PC_IP, ipInput.text.toString().trim()).apply()
                setPcStatus("IP saved")
            }
        }

        val testLabel = TextView(this).apply { text = "Test phone -> PC without the watch:" }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for ((label, action) in listOf("Previous" to "prev", "Next" to "next")) {
            row.addView(Button(this).apply {
                text = label
                setOnClickListener { sendToPc(action) }
            })
        }
        val reload = Button(this).apply {
            text = "Search for the watch again"
            setOnClickListener { registerWithWatches() }
        }

        for (v in listOf(watchStatus, lastMessage, pcStatus, ipLabel, ipInput, save, testLabel, row, reload)) {
            root.addView(v)
        }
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
