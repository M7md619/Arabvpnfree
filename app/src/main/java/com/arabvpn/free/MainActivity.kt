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
    private var showOnlyPriority = false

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
        btnFilterTarget.setOnClickListener {
            showOnlyPriority = !showOnlyPriority
            btnFilterTarget.text = if (showOnlyPriority) "عرض الكل" else "الدول المستهدفة فقط"
            updateList()
        }

        loadServers()
    }

    private fun loadServers() {
        progressBar.visibility = View.VISIBLE
        btnRefresh.isEnabled = false

        lifecycleScope.launch {
            try {
                allServers = VpnGateRepository.
