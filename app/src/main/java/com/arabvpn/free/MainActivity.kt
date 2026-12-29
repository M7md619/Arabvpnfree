package com.arabvpn.free

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Base64
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : AppCompatActivity() {

    private lateinit var tvStats: TextView
    private lateinit var btnRefresh: Button
    private lateinit var btnFilterTarget: Button
    private lateinit var progressBar: ProgressBar
    private lateinit var recyclerView: RecyclerView

    private var allServers: List<VpnServer> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvStats = findViewById(R.id.tvStats)
        btnRefresh = findViewById(R.id.btnRefresh)
        btnFilterTarget = findViewById(R.id.btnFilterTarget)
        progressBar = findViewById(R.id.progressBar)
        recyclerView = findViewById(R.id.recyclerView)

        recyclerView.layoutManager = LinearLayoutManager(this)

        btnRefresh.setOnClickListener { loadServers() }
        btnFilterTarget.text = "سيرفرات السعودية (V2Ray)"
        btnFilterTarget.setOnClickListener {
            showSaudiV2RayDialog()
        }

        loadServers()
    }

    private fun loadServers() {
        progressBar.visibility = View.VISIBLE
        btnRefresh.isEnabled = false

        lifecycleScope.launch {
            try {
                allServers = VpnGateRepository.fetchServers()
                updateList()
            } catch (e: Exception) {
                Toast.makeText(
                    this@MainActivity,
                    "تعذر جلب السيرفرات: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                progressBar.visibility = View.GONE
                btnRefresh.isEnabled = true
            }
        }
    }

    private fun updateList() {
        val priorityCount = allServers.count { it.countryShort in VpnGateRepository.PRIORITY_COUNTRIES }
        tvStats.text = "الإجمالي: ${allServers.size} | المستهدفة (SA/AE/UA/PL): $priorityCount"

        recyclerView.adapter = ServerAdapter(
            servers = allServers,
            onCopyIp = { server ->
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = ClipData.newPlainText("VPN IP", server.ip)
                clipboard.setPrimaryClip(clip)
                Toast.makeText(this, "تم نسخ IP: ${server.ip}", Toast.LENGTH_SHORT).show()
            },
            onConnect = { server ->
                saveAndOpenOvpn(server)
            }
        )
    }

    private fun saveAndOpenOvpn(server: VpnServer) {
        try {
            val decodedBytes = Base64.decode(server.ovpnConfigBase64, Base64.DEFAULT)
            val safeName = "vpn_${server.countryShort}_${server.ip.replace(".", "_")}.ovpn"
            val file = File(cacheDir, safeName)
            file.writeBytes(decodedBytes)

            val uri = FileProvider.getUriForFile(
                this,
                "${packageName}.fileprovider",
                file
            )

            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/x-openvpn-profile")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            try {
                startActivity(intent)
            } catch (e: Exception) {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/x-openvpn-profile"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                startActivity(
                    Intent.createChooser(shareIntent, "افتح الملف باستخدام OpenVPN Connect")
                )
            }
        } catch (e: Exception) {
            Toast.makeText(
                this,
                "تعذر تجهيز ملف الاتصال: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun showSaudiV2RayDialog() {
        lifecycleScope.launch {
            Toast.makeText(this@MainActivity, "جاري جلب سيرفرات السعودية...", Toast.LENGTH_SHORT).show()
            try {
                val configs = VpnGateRepository.fetchSaudiV2RayConfigs()
                if (configs.isEmpty()) {
                    Toast.makeText(
                        this@MainActivity,
                        "لا توجد سيرفرات V2Ray سعودية حالياً",
                        Toast.LENGTH_LONG
                    ).show()
                    return@launch
                }

                val labels = configs.mapIndexed { idx, link ->
                    val protocol = link.substringBefore("://").uppercase()
                    "سيرفر السعودية #${idx + 1} ($protocol)"
                }.toTypedArray()

                AlertDialog.Builder(this@MainActivity)
                    .setTitle("سيرفرات السعودية المتاحة (${configs.size})")
                    .setItems(labels) { _, which ->
                        val selectedConfig = configs[which]
                        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("V2Ray SA", selectedConfig))
                        Toast.makeText(
                            this@MainActivity,
                            "تم نسخ سيرفر السعودية! افتح v2rayNG واضغط لصق من الحافظة",
                            Toast.LENGTH_LONG
                        ).show()

                        val launchIntent = packageManager.getLaunchIntentForPackage("com.v2ray.ang")
                        if (launchIntent != null) {
                            startActivity(launchIntent)
                        }
                    }
                    .setNegativeButton("إغلاق", null)
                    .show()
            } catch (e: Exception) {
                Toast.makeText(
                    this@MainActivity,
                    "تعذر جلب سيرفرات السعودية: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private class ServerAdapter(
        private val servers: List<VpnServer>,
        private val onCopyIp: (VpnServer) -> Unit,
        private val onConnect: (VpnServer) -> Unit
    ) : RecyclerView.Adapter<ServerAdapter.ViewHolder>() {

        class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val tvCountry: TextView = view.findViewById(R.id.tvCountry)
            val tvDetails: TextView = view.findViewById(R.id.tvDetails)
            val btnCopyIp: Button = view.findViewById(R.id.btnCopyIp)
            val btnConnect: Button = view.findViewById(R.id.btnConnect)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_server, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val server = servers[position]
            holder.tvCountry.text = "${server.countryLong} (${server.countryShort}) • ${server.ip}"
            holder.tvDetails.text = String.format(
                "السرعة: %.1f Mbps  |  البنج: %s",
                server.speedMbps,
                server.pingMs
            )
            holder.btnCopyIp.setOnClickListener { onCopyIp(server) }
            holder.btnConnect.setOnClickListener { onConnect(server) }
        }

        override fun getItemCount(): Int = servers.size
    }
}
