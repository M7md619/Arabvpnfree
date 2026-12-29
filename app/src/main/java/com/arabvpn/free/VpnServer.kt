package com.arabvpn.free

data class VpnServer(
    val hostName: String,
    val ip: String,
    val countryLong: String,
    val countryShort: String,
    val speedMbps: Double,
    val pingMs: String,
    val ovpnConfigBase64: String
)
