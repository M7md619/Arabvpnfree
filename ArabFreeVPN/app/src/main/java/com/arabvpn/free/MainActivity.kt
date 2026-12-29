package com.arabvpn.free

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.util.Base64
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var serversContainer: LinearLayout
    private lateinit var btnRefresh: Button
    private lateinit var btnToggleAll: Button

    private var allServers: List<VpnServer> = emptyList()
    private var showAllFallback = false
    private val scope = CoroutineScope(Dispatchers.Main + Job())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvStatus = findViewById(R.id.tvStatus)
        progressBar = findViewById(R.id.progressBar)
        serversContainer = findViewById(R.id.serversContainer)
        btnRefresh = findViewById(R.id.btnRefresh)
        btnToggleAll = findViewById(R.id.btnToggleAll)

        btnRefresh.setOnClickListener { loadServers() }
        btnToggleAll.setOnClickListener {
            showAllFallback = !showAllFallback
            btnToggleAll.text = if (showAllFallback) "الدول المستهدفة فقط" else "عرض البدائل"
            renderServers()
        }

        loadServers()
    }

    private fun loadServers() {
        progressBar.visibility = View.VISIBLE
        btnRefresh.isEnabled = false
        tvStatus.text = "جاري جلب السيرفرات المجانية..."
        serversContainer.removeAllViews()

        scope.launch {
            try {
                allServers = VpnGateRepository.fetchServers()
                renderServers()
            } catch (e: Exception) {
                tvStatus.text = "تعذر الجلب: ${e.message}"
                Toast.makeText(this@MainActivity, "تأكد من الاتصال بالإنترنت وحاول مرة أخرى", Toast.LENGTH_LONG).show()
            } finally {
                progressBar.visibility = View.GONE
                btnRefresh.isEnabled = true
            }
        }
    }

    private fun renderServers() {
        serversContainer.removeAllViews()
        val priority = VpnGateRepository.PRIORITY_COUNTRIES

        val filtered = if (showAllFallback) {
            allServers.take(30)
        } else {
            allServers.filter { it.countryShort in priority }
                .sortedBy { priority.indexOf(it.countryShort) }
        }

        val targetCount = allServers.count { it.countryShort in priority }
        tvStatus.text = "الإجمالي: ${allServers.size} | المستهدفة (SA/AE/UA/PL): $targetCount"

        if (filtered.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = "لا توجد سيرفرات نشطة حالياً في (السعودية، الإمارات، أوكرانيا، بولندا) ضمن قائمة VPN Gate.\n\nاضغط على (عرض البدائل) لإظهار أسرع السيرفرات المجانية المتاحة الآن."
                setTextColor(Color.parseColor("#E0E6ED"))
                textSize = 15f
                gravity = Gravity.CENTER
                setPadding(16, 48, 16, 16)
            }
            serversContainer.addView(emptyTv)
            return
        }

        filtered.forEach { server ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(Color.parseColor("#1C2541"))
                setPadding(28, 24, 28, 24)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, 0, 0, 20) }
            }

            val title = TextView(this).apply {
                text = "${countryArabicName(server.countryShort)} (${server.countryShort})  •  ${server.ip}"
                setTextColor(Color.WHITE)
                textSize = 16f
            }

            val speedStr = String.format(Locale.US, "%.1f Mbps", server.speedMbps)
            val details = TextView(this).apply {
                text = "السرعة: $speedStr   |   البنج: ${server.pingMs}"
                setTextColor(Color.parseColor("#A0B0C8"))
                textSize = 13f
                setPadding(0, 6, 0, 14)
            }

            val btnRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }

            val btnSaveOpen = Button(this).apply {
                text = "اتصال (تصدير .ovpn)"
                setBackgroundColor(Color.parseColor("#198754"))
                setTextColor(Color.WHITE)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = 8
                }
                setOnClickListener { saveAndOpenOvpn(server) }
            }

            val btnCopyIp = Button(this).apply {
                text = "نسخ IP"
                setBackgroundColor(Color.parseColor("#3A506B"))
                setTextColor(Color.WHITE)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                setOnClickListener {
                    val cb = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cb.setPrimaryClip(ClipData.newPlainText("VPN IP", server.ip))
                    Toast.makeText(this@MainActivity, "تم نسخ IP: ${server.ip}", Toast.LENGTH_SHORT).show()
                }
            }

            btnRow.addView(btnSaveOpen)
            btnRow.addView(btnCopyIp)

            card.addView(title)
            card.addView(details)
            card.addView(btnRow)
            serversContainer.addView(card)
        }
    }

    private fun saveAndOpenOvpn(server: VpnServer) {
        try {
            val decoded = Base64.decode(server.ovpnConfigBase64, Base64.DEFAULT)
            val dir = File(getExternalFilesDir(null), "ovpn").apply { mkdirs() }
            val file = File(dir, "${server.countryShort}_${server.ip}.ovpn")
            file.writeBytes(decoded)

            Toast.makeText(this, "تم حفظ ملف الإعداد: ${file.name}", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "خطأ في حفظ الملف: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun countryArabicName(code: String): String = when (code) {
        "SA" -> "السعودية"
        "AE" -> "الإمارات"
        "UA" -> "أوكرانيا"
        "PL" -> "بولندا"
        else -> code
    }
}
