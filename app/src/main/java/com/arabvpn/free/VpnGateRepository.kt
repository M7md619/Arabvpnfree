package com.arabvpn.free

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

object VpnGateRepository {

    private const val API_URL = "https://raw.githubusercontent.com/M7md619/Arabvpnfree/main/servers.csv"
    val PRIORITY_COUNTRIES = listOf("SA", "AE", "UA", "PL")

    suspend fun fetchServers(): List<VpnServer> = withContext(Dispatchers.IO) {
        val result = mutableListOf<VpnServer>()
        val url = URL(API_URL)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 20000
            setRequestProperty("User-Agent", "Mozilla/5.0")
        }

        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                throw Exception("HTTP Error: ${conn.responseCode}")
            }

            BufferedReader(InputStreamReader(conn.inputStream)).use { reader ->
                reader.lineSequence().forEach { line ->
                    if (line.isBlank() || line.startsWith("*") || line.startsWith("#")) {
                        return@forEach
                    }
                    val cols = line.split(",")
                    if (cols.size >= 15) {
                        val host = cols[0].trim()
                        val ip = cols[1].trim()
                        val ping = cols[3].trim()
                        val speedBps = cols[4].trim().toDoubleOrNull() ?: 0.0
                        val countryLong = cols[5].trim()
                        val countryShort = cols[6].trim().uppercase()
                        val ovpnBase64 = cols[14].trim()

                        if (ovpnBase64.isNotEmpty()) {
                            result.add(
                                VpnServer(
                                    hostName = host,
                                    ip = ip,
                                    countryLong = countryLong,
                                    countryShort = countryShort,
                                    speedMbps = speedBps / 1_000_000.0,
                                    pingMs = if (ping.isEmpty() || ping == "-") "--" else "$ping ms",
                                    ovpnConfigBase64 = ovpnBase64
                                )
                            )
                        }
                    }
                }
            }
        } finally {
            conn.disconnect()
        }

        return@withContext result.sortedByDescending { it.speedMbps }
    }
        private const val SAUDI_V2RAY_URL = "https://raw.githubusercontent.com/M7md619/Arabvpnfree/main/saudi_v2ray.txt"

    suspend fun fetchSaudiV2RayConfigs(): List<String> = withContext(Dispatchers.IO) {
        val configs = mutableListOf<String>()
        val url = URL(SAUDI_V2RAY_URL)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 20000
            setRequestProperty("User-Agent", "Mozilla/5.0")
        }
        try {
            if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                BufferedReader(InputStreamReader(conn.inputStream)).use { reader ->
                    reader.lineSequence().forEach { line ->
                        val trimmed = line.trim()
                        if (trimmed.isNotEmpty() && !trimmed.startsWith("#")) {
                            configs.add(trimmed)
                        }
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
        return@withContext configs
    }

}

