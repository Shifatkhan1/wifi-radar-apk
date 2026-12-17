package com.tracker.wifiradar

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.*
import java.util.concurrent.Executors
import kotlin.concurrent.thread
import kotlin.math.pow

class MainActivity : AppCompatActivity() {

    private lateinit var wifiManager: WifiManager
    private lateinit var tvStatus: TextView

    // Tabs & Layouts
    private lateinit var tabRadar: Button
    private lateinit var tabHotspot: Button
    private lateinit var tabShare: Button
    private lateinit var layoutRadar: LinearLayout
    private lateinit var layoutHotspot: LinearLayout
    private lateinit var layoutShare: LinearLayout

    // Radar UI
    private val radarList = ArrayList<String>()
    private lateinit var radarAdapter: ArrayAdapter<String>
    private val kalmanFilters = HashMap<String, SimpleKalmanFilter>()

    // Hotspot Scanner UI
    private val hotspotList = ArrayList<String>()
    private lateinit var hotspotAdapter: ArrayAdapter<String>

    // File Share Server UI
    private var serverSocket: ServerSocket? = null
    private var isServerRunning = false
    private var sharedFileUri: Uri? = null
    private var sharedFileName: String = "No file selected"
    private lateinit var tvServerInfo: TextView
    private lateinit var tvIncomingMessages: TextView
    private lateinit var btnToggleServer: Button

    private val pickFileLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            sharedFileUri = uri
            sharedFileName = getFileName(uri)
            updateServerInfoText()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        wifiManager = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        tvStatus = findViewById(R.id.tvStatus)

        tabRadar = findViewById(R.id.tabRadar)
        tabHotspot = findViewById(R.id.tabHotspot)
        tabShare = findViewById(R.id.tabShare)
        layoutRadar = findViewById(R.id.layoutRadar)
        layoutHotspot = findViewById(R.id.layoutHotspot)
        layoutShare = findViewById(R.id.layoutShare)

        // Setup Radar List
        val lvRadar: ListView = findViewById(R.id.lvRadar)
        radarAdapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, radarList)
        lvRadar.adapter = radarAdapter

        // Setup Hotspot List
        val lvHotspot: ListView = findViewById(R.id.lvHotspot)
        hotspotAdapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, hotspotList)
        lvHotspot.adapter = hotspotAdapter

        // Setup Share UI
        tvServerInfo = findViewById(R.id.tvServerInfo)
        tvIncomingMessages = findViewById(R.id.tvIncomingMessages)
        btnToggleServer = findViewById(R.id.btnToggleServer)

        checkPermissions()

        // Tab Switching
        tabRadar.setOnClickListener { switchTab(1) }
        tabHotspot.setOnClickListener { switchTab(2) }
        tabShare.setOnClickListener { switchTab(3) }

        // Tab 1 Action: Radar Scan
        findViewById<Button>(R.id.btnScanRadar).setOnClickListener {
            scanWifiSignals()
        }

        // Tab 2 Action: Hotspot Subnet & Port Scan
        findViewById<Button>(R.id.btnScanHotspot).setOnClickListener {
            scanHotspotClients()
        }

        // Tab 3 Actions: Pick File & Start/Stop Local HTTP Server
        findViewById<Button>(R.id.btnPickFile).setOnClickListener {
            pickFileLauncher.launch("*/*")
        }

        btnToggleServer.setOnClickListener {
            if (isServerRunning) stopWebServer() else startWebServer()
        }
    }

    private fun switchTab(index: Int) {
        layoutRadar.visibility = if (index == 1) View.VISIBLE else View.GONE
        layoutHotspot.visibility = if (index == 2) View.VISIBLE else View.GONE
        layoutShare.visibility = if (index == 3) View.VISIBLE else View.GONE

        tabRadar.setBackgroundColor(if (index == 1) 0xFF1F6FEB.toInt() else 0xFF21262D.toInt())
        tabHotspot.setBackgroundColor(if (index == 2) 0xFF1F6FEB.toInt() else 0xFF21262D.toInt())
        tabShare.setBackgroundColor(if (index == 3) 0xFF1F6FEB.toInt() else 0xFF21262D.toInt())
    }

    // ==================== ১. Wi-Fi Signal & Distance Radar ====================
    private fun scanWifiSignals() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            tvStatus.text = "Location permission required for Wi-Fi scan"
            return
        }
        @Suppress("DEPRECATION")
        wifiManager.startScan()
        val results = wifiManager.scanResults.sortedByDescending { it.level }

        radarList.clear()
        for (res in results) {
            val ssid = if (res.SSID.isNullOrEmpty()) "[Hidden Hotspot]" else res.SSID
            val bssid = res.BSSID ?: "Unknown"
            val filter = kalmanFilters.getOrPut(bssid) { SimpleKalmanFilter(res.level.toDouble()) }
            val smoothRssi = filter.update(res.level.toDouble())
            val tx1m = if (res.frequency > 4900) -52.0 else -45.0
            val dist = 10.0.pow((tx1m - smoothRssi) / (10.0 * 2.8))

            radarList.add("$ssid\nMAC: $bssid | ${"%.1f".format(smoothRssi)} dBm (~${"%.2f".format(dist)} m)")
        }
        radarAdapter.notifyDataSetChanged()
        tvStatus.text = "Radar: ${results.size} signals found"
    }

    // ==================== ২. Hotspot Connected IP & Open Port Scanner ====================
    private fun scanHotspotClients() {
        val localIp = getHotspotLocalIp()
        if (localIp == null) {
            tvStatus.text = "Hotspot or Wi-Fi IP not found. Turn on Hotspot first!"
            return
        }

        val prefix = localIp.substringBeforeLast(".") + "."
        tvStatus.text = "Scanning subnet ${prefix}1-254 (Host IP: $localIp)..."
        hotspotList.clear()
        hotspotAdapter.notifyDataSetChanged()

        val executor = Executors.newFixedThreadPool(40)
        val portsToCheck = listOf(80, 8080, 21, 2221, 5555)

        for (i in 1..254) {
            val targetIp = "$prefix$i"
            if (targetIp == localIp) continue

            executor.execute {
                try {
                    val addr = InetAddress.getByName(targetIp)
                    if (addr.isReachable(350)) {
                        val hostName = addr.canonicalHostName
                        val openPorts = mutableListOf<Int>()
                        for (port in portsToCheck) {
                            if (isPortOpen(targetIp, port, 150)) {
                                openPorts.add(port)
                            }
                        }
                        val portText = if (openPorts.isEmpty()) "None (Secured)" else openPorts.joinToString(", ")
                        val entry = "📱 IP: $targetIp\nHost: $hostName\nOpen Ports: $portText"
                        runOnUiThread {
                            hotspotList.add(entry)
                            hotspotAdapter.notifyDataSetChanged()
                            tvStatus.text = "Found ${hotspotList.size} connected device(s)"
                        }
                    }
                } catch (_: Exception) {}
            }
        }
    }

    private fun isPortOpen(ip: String, port: Int, timeoutMs: Int): Boolean {
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(ip, port), timeoutMs)
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    // ==================== ৩. Offline HTTP File Share & Chat Server ====================
    private fun startWebServer() {
        val ip = getHotspotLocalIp() ?: "192.168.43.1"
        isServerRunning = true
        btnToggleServer.text = "Stop Server"
        btnToggleServer.setBackgroundColor(0xFFDA3633.toInt())
        updateServerInfoText(ip)

        thread {
            try {
                serverSocket = ServerSocket(8080)
                while (isServerRunning) {
                    val client = serverSocket?.accept() ?: break
                    handleHttpClient(client)
                }
            } catch (_: Exception) {}
        }
    }

    private fun stopWebServer() {
        isServerRunning = false
        serverSocket?.close()
        btnToggleServer.text = "Start Offline Web Server (Port 8080)"
        btnToggleServer.setBackgroundColor(0xFF238636.toInt())
        tvServerInfo.text = "Server Stopped."
    }

    private fun handleHttpClient(client: Socket) {
        thread {
            try {
                val reader = BufferedReader(InputStreamReader(client.getInputStream()))
                val out: OutputStream = client.getOutputStream()
                val requestLine = reader.readLine() ?: return@thread

                if (requestLine.startsWith("GET /download") && sharedFileUri != null) {
                    val inputStream = contentResolver.openInputStream(sharedFileUri!!)
                    val bytes = inputStream?.readBytes() ?: ByteArray(0)
                    inputStream?.close()

                    val header = "HTTP/1.1 200 OK\r\n" +
                            "Content-Type: application/octet-stream\r\n" +
                            "Content-Disposition: attachment; filename=\"$sharedFileName\"\r\n" +
                            "Content-Length: ${bytes.size}\r\n\r\n"
                    out.write(header.toByteArray())
                    out.write(bytes)
                } else {
                    if (requestLine.startsWith("GET /msg?text=")) {
                        val rawMsg = requestLine.substringAfter("text=").substringBefore(" ")
                        val decodedMsg = URLDecoder.decode(rawMsg, "UTF-8")
                        val clientIp = client.inetAddress.hostAddress
                        runOnUiThread {
                            tvIncomingMessages.append("\n[$clientIp]: $decodedMsg")
                        }
                    }

                    val downloadBtn = if (sharedFileUri != null)
                        "<a href='/download'><button style='padding:12px 20px;background:#238636;color:#fff;border:none;border-radius:6px;font-size:16px;'>⬇️ Download: $sharedFileName</button></a>"
                    else "<p style='color:#8b949e;'>No file shared by host yet.</p>"

                    val html = """
                        <!DOCTYPE html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'>
                        <title>Offline Hotspot Share</title></head>
                        <body style='background:#0d1117;color:#c9d1d9;font-family:sans-serif;padding:20px;'>
                        <h2 style='color:#58a6ff;'>📡 Offline Hotspot Share</h2>
                        $downloadBtn
                        <hr style='border-color:#30363d;margin:20px 0;'>
                        <form action='/msg' method='get'>
                        <input type='text' name='text' placeholder='Send message to host...' style='padding:10px;width:70%;border-radius:6px;border:1px solid #30363d;background:#161b22;color:#fff;'>
                        <button type='submit' style='padding:10px 14px;background:#1f6feb;color:#fff;border:none;border-radius:6px;'>Send</button>
                        </form></body></html>
                    """.trimIndent()

                    val response = "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=UTF-8\r\nContent-Length: ${html.toByteArray().size}\r\n\r\n$html"
                    out.write(response.toByteArray())
                }
                out.flush()
                client.close()
            } catch (_: Exception) {}
        }
    }

    private fun updateServerInfoText(ip: String = getHotspotLocalIp() ?: "192.168.43.1") {
        if (isServerRunning) {
            tvServerInfo.text = "🟢 Server LIVE!\nOpen on connected phone's browser:\nhttp://$ip:8080\n\nShared File: $sharedFileName"
        } else {
            tvServerInfo.text = "Selected File: $sharedFileName\nPress 'Start Offline Web Server' to share."
        }
    }

    private fun getHotspotLocalIp(): String? {
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            for (intf in interfaces) {
                if (!intf.isUp || intf.isLoopback) continue
                for (addr in intf.inetAddresses) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        if (ip.startsWith("192.168.") || ip.startsWith("172.")) return ip
                    }
                }
            }
        } catch (_: Exception) {}
        return null
    }

    private fun getFileName(uri: Uri): String {
        var name = "shared_file"
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && index >= 0) name = cursor.getString(index)
        }
        return name
    }

    private fun checkPermissions() {
        val perms = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.NEARBY_WIFI_DEVICES)
        }
        val missing = perms.filter { ActivityCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) ActivityCompat.requestPermissions(this, missing.toTypedArray(), 101)
    }

    override fun onDestroy() {
        super.onDestroy()
        stopWebServer()
    }

    class SimpleKalmanFilter(initialValue: Double) {
        private var estimate = initialValue
        private var errorCovariance = 1.0
        fun update(measurement: Double): Double {
            errorCovariance += 0.05
            val gain = errorCovariance / (errorCovariance + 4.0)
            estimate += gain * (measurement - estimate)
            errorCovariance *= (1.0 - gain)
            return estimate
        }
    }
}
