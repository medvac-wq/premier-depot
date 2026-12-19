package fr.signalscout.mobile

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.net.wifi.WifiManager
import android.content.Context
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {
    private lateinit var browser: WebView
    private lateinit var panel: LinearLayout
    private lateinit var output: TextView
    private val bleRecords = mutableMapOf<String, MutableList<Int>>()
    private var scanCallback: ScanCallback? = null
    private val permissions = arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.BLUETOOTH_SCAN,
        Manifest.permission.BLUETOOTH_CONNECT
    )
    private fun permitted(permission: String) = checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.rgb(13, 19, 30)) }
        val controls = LinearLayout(this)
        fun button(label: String, action: () -> Unit) {
            controls.addView(Button(this).apply { text = label; setOnClickListener { action() } }, LinearLayout.LayoutParams(0, -2, 1f))
        }
        button("Application") { browser.visibility = View.VISIBLE; panel.visibility = View.GONE }
        button("Radio") { browser.visibility = View.GONE; panel.visibility = View.VISIBLE }
        button("Wi-Fi") { scanWifi() }
        button("BLE") { scanBle() }
        root.addView(controls)
        browser = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            webViewClient = WebViewClient()
            webChromeClient = WebChromeClient()
            loadUrl("https://grumpy-signal-pulse-scan.base44.app")
        }
        panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        output = TextView(this).apply { setTextColor(Color.WHITE); textSize = 13f; setPadding(16, 16, 16, 16); text = "Autorisez la localisation et le Bluetooth, puis lancez une mesure." }
        panel.addView(ScrollView(this).apply { addView(output) })
        root.addView(browser, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(panel, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        if (!permissions.all(::permitted)) requestPermissions(permissions, 100)
    }

    private fun showRadio(text: String) {
        browser.visibility = View.GONE
        panel.visibility = View.VISIBLE
        output.text = text
    }

    @SuppressLint("MissingPermission")
    private fun scanWifi() {
        if (!permitted(Manifest.permission.ACCESS_FINE_LOCATION)) {
            showRadio("Autorisation de localisation nécessaire pour le Wi-Fi.")
            requestPermissions(permissions, 100)
            return
        }
        try {
            val wifi = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val refreshed = wifi.startScan()
            val records = JSONArray()
            for (ap in wifi.scanResults) {
                records.put(JSONObject().apply {
                    put("ssid", ap.SSID)
                    put("bssid", ap.BSSID)
                    put("rssiDbm", ap.level)
                    put("frequencyMHz", ap.frequency)
                    put("timestampUs", ap.timestamp)
                    put("capabilities", ap.capabilities)
                })
            }
            showRadio(JSONObject().put("source", "android-wifi").put("newScanRequested", refreshed).put("note", "Les résultats peuvent provenir du cache Android et être limités en fréquence.").put("networks", records).toString(2))
        } catch (e: Exception) { showRadio("Erreur Wi-Fi : ${e.message}") }
    }

    @SuppressLint("MissingPermission")
    private fun scanBle() {
        if (!permitted(Manifest.permission.BLUETOOTH_SCAN) || !permitted(Manifest.permission.BLUETOOTH_CONNECT)) {
            showRadio("Autorisation Bluetooth nécessaire.")
            requestPermissions(permissions, 100)
            return
        }
        try {
            val manager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
            val scanner = manager.adapter?.bluetoothLeScanner ?: run { showRadio("Bluetooth BLE indisponible ou désactivé."); return }
            scanCallback?.let { scanner.stopScan(it) }
            bleRecords.clear()
            val cb = object : ScanCallback() {
                override fun onScanResult(callbackType: Int, result: ScanResult) {
                    val key = result.device.address
                    val values = bleRecords.getOrPut(key) { mutableListOf() }
                    values.add(result.rssi)
                    if (values.size > 100) values.removeAt(0)
                    val records = JSONArray()
                    for ((address, samples) in bleRecords) {
                        val sorted = samples.sorted()
                        records.put(JSONObject().put("address", address)
                            .put("samples", samples.size)
                            .put("lastRssiDbm", samples.last())
                            .put("medianRssiDbm", sorted[sorted.size / 2])
                            .put("meanRssiDbm", samples.average()))
                    }
                    runOnUiThread { showRadio(JSONObject().put("source", "android-ble").put("devices", records).toString(2)) }
                }
                override fun onScanFailed(errorCode: Int) { runOnUiThread { showRadio("Échec du scan BLE : $errorCode") } }
            }
            scanCallback = cb
            scanner.startScan(cb)
            showRadio("Scan Bluetooth BLE démarré. Appuyez sur Application ou Wi-Fi pour changer de vue.")
        } catch (e: Exception) { showRadio("Erreur Bluetooth : ${e.message}") }
    }

    @SuppressLint("MissingPermission")
    override fun onDestroy() {
        try {
            val manager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
            scanCallback?.let { manager.adapter?.bluetoothLeScanner?.stopScan(it) }
        } catch (_: Exception) {}
        browser.destroy()
        super.onDestroy()
    }
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (browser.visibility != View.VISIBLE) {
            browser.visibility = View.VISIBLE; panel.visibility = View.GONE
        } else if (browser.canGoBack()) browser.goBack() else super.onBackPressed()
    }
}
