package com.safetyaza.vpn.model

import org.json.JSONObject

data class VlessConfig(
    val id: String,
    val remark: String,
    val rawUri: String,
    val uuid: String,
    val address: String,
    val port: Int,
    val encryption: String = "none",
    val flow: String = "",
    val network: String = "tcp",
    val security: String = "none",
    val sni: String = "",
    val fingerprint: String = "chrome",
    val publicKey: String = "",
    val shortId: String = "",
    val spiderX: String = "",
    val alpn: String = "",
    val allowInsecure: Boolean = false,
    val path: String = "",
    val host: String = "",
    val headerType: String = "",
    val serviceName: String = "",
    val grpcMode: String = "",
    val authority: String = "",
    val xhttpMode: String = ""
) {
    val protocolBadge: String
        get() {
            val sec = when (security.lowercase()) {
                "reality" -> "Reality"
                "tls" -> "TLS"
                else -> "Plain"
            }
            val net = network.uppercase().ifBlank { "TCP" }
            return "VLESS · $sec · $net"
        }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("remark", remark)
        put("rawUri", rawUri)
        put("uuid", uuid)
        put("address", address)
        put("port", port)
        put("encryption", encryption)
        put("flow", flow)
        put("network", network)
        put("security", security)
        put("sni", sni)
        put("fingerprint", fingerprint)
        put("publicKey", publicKey)
        put("shortId", shortId)
        put("spiderX", spiderX)
        put("alpn", alpn)
        put("allowInsecure", allowInsecure)
        put("path", path)
        put("host", host)
        put("headerType", headerType)
        put("serviceName", serviceName)
        put("grpcMode", grpcMode)
        put("authority", authority)
        put("xhttpMode", xhttpMode)
    }

    companion object {
        fun fromJson(json: JSONObject): VlessConfig = VlessConfig(
            id = json.getString("id"),
            remark = json.optString("remark", ""),
            rawUri = json.optString("rawUri", ""),
            uuid = json.getString("uuid"),
            address = json.getString("address"),
            port = json.getInt("port"),
            encryption = json.optString("encryption", "none"),
            flow = json.optString("flow", ""),
            network = json.optString("network", "tcp"),
            security = json.optString("security", "none"),
            sni = json.optString("sni", ""),
            fingerprint = json.optString("fingerprint", "chrome"),
            publicKey = json.optString("publicKey", ""),
            shortId = json.optString("shortId", ""),
            spiderX = json.optString("spiderX", ""),
            alpn = json.optString("alpn", ""),
            allowInsecure = json.optBoolean("allowInsecure", false),
            path = json.optString("path", ""),
            host = json.optString("host", ""),
            headerType = json.optString("headerType", ""),
            serviceName = json.optString("serviceName", ""),
            grpcMode = json.optString("grpcMode", ""),
            authority = json.optString("authority", ""),
            xhttpMode = json.optString("xhttpMode", "")
        )
    }
}

enum class VpnConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    DISCONNECTING
}

data class VpnRuntimeState(
    val state: VpnConnectionState = VpnConnectionState.DISCONNECTED,
    val connectedAtMillis: Long? = null,
    val pingMs: Long? = null,
    val isMeasuringPing: Boolean = false,
    val activeProfileName: String? = null,
    val errorMessage: String? = null
)
