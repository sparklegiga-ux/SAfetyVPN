package com.safetyaza.vpn.parser

import com.safetyaza.vpn.AppConfig
import com.safetyaza.vpn.model.VlessConfig
import org.json.JSONArray
import org.json.JSONObject

object XrayConfigBuilder {

    private val PRIVATE_CIDRS = listOf(
        "10.0.0.0/8",
        "172.16.0.0/12",
        "192.168.0.0/16",
        "127.0.0.0/8",
        "169.254.0.0/16",
        "fc00::/7",
        "fe80::/10"
    )

    fun buildXrayConfig(
        profile: VlessConfig,
        includeTunInbound: Boolean = true
    ): String {
        val root = JSONObject()

        root.put("log", JSONObject().apply {
            put("loglevel", "warning")
        })

        root.put("dns", JSONObject().apply {
            put("queryStrategy", "UseIPv4")
            put("servers", JSONArray().apply {
                put("https://${AppConfig.DNS_PRIMARY}/dns-query")
                put(AppConfig.DNS_PRIMARY)
                put(AppConfig.DNS_SECONDARY)
            })
        })

        val inbounds = JSONArray()
        if (includeTunInbound) {
            inbounds.put(buildTunInbound())
        }
        root.put("inbounds", inbounds)

        val outbounds = JSONArray().apply {
            put(buildVlessOutbound(profile))
            put(JSONObject().apply {
                put("tag", "direct")
                put("protocol", "freedom")
            })
            put(JSONObject().apply {
                put("tag", "block")
                put("protocol", "blackhole")
            })
        }
        root.put("outbounds", outbounds)

        root.put("routing", buildRouting(includeTunInbound))

        return root.toString(2)
    }

    private fun buildTunInbound(): JSONObject = JSONObject().apply {
        put("tag", "tun-in")
        put("protocol", "tun")
        put("settings", JSONObject().apply {
            put("name", "xray0")
            put("MTU", AppConfig.VPN_MTU)
            put("userLevel", 8)
        })
        put("sniffing", JSONObject().apply {
            put("enabled", true)
            put("destOverride", JSONArray().apply {
                put("http")
                put("tls")
                put("quic")
            })
            put("routeOnly", false)
        })
    }

    private fun buildVlessOutbound(profile: VlessConfig): JSONObject {
        val user = JSONObject().apply {
            put("id", profile.uuid)
            put("encryption", profile.encryption.ifBlank { "none" })
            if (profile.flow.isNotBlank()) {
                put("flow", profile.flow)
            }
            put("level", 8)
        }

        val vnextItem = JSONObject().apply {
            put("address", profile.address)
            put("port", profile.port)
            put("users", JSONArray().put(user))
        }

        return JSONObject().apply {
            put("tag", "proxy")
            put("protocol", "vless")
            put("settings", JSONObject().apply {
                put("vnext", JSONArray().put(vnextItem))
            })
            put("streamSettings", buildStreamSettings(profile))
        }
    }

    private fun buildStreamSettings(profile: VlessConfig): JSONObject {
        val normalizedNetwork = when (val n = profile.network.lowercase()) {
            "raw", "tcp", "" -> "tcp"
            "splithttp" -> "xhttp"
            else -> n
        }

        return JSONObject().apply {
            put("network", normalizedNetwork)
            put("security", profile.security.lowercase().ifBlank { "none" })

            when (profile.security.lowercase()) {
                "reality" -> put("realitySettings", JSONObject().apply {
                    put("show", false)
                    put("fingerprint", profile.fingerprint.ifBlank { "chrome" })
                    put("serverName", profile.sni)
                    put("publicKey", profile.publicKey)
                    put("shortId", profile.shortId)
                    put("spiderX", profile.spiderX.ifBlank { "/" })
                })

                "tls" -> put("tlsSettings", JSONObject().apply {
                    if (profile.sni.isNotBlank()) {
                        put("serverName", profile.sni)
                    }
                    put("allowInsecure", profile.allowInsecure)
                    if (profile.fingerprint.isNotBlank()) {
                        put("fingerprint", profile.fingerprint)
                    }
                    if (profile.alpn.isNotBlank()) {
                        val alpnArray = JSONArray()
                        profile.alpn.split(',')
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .forEach { alpnArray.put(it) }
                        if (alpnArray.length() > 0) {
                            put("alpn", alpnArray)
                        }
                    }
                })
            }

            when (normalizedNetwork) {
                "ws" -> put("wsSettings", JSONObject().apply {
                    put("path", profile.path.ifBlank { "/" })
                    if (profile.host.isNotBlank()) {
                        put("headers", JSONObject().apply {
                            put("Host", profile.host)
                        })
                    }
                })

                "grpc" -> put("grpcSettings", JSONObject().apply {
                    put("serviceName", profile.serviceName)
                    put("multiMode", profile.grpcMode.equals("multi", ignoreCase = true))
                    if (profile.authority.isNotBlank()) {
                        put("authority", profile.authority)
                    }
                })

                "xhttp" -> put("xhttpSettings", JSONObject().apply {
                    put("path", profile.path.ifBlank { "/" })
                    if (profile.host.isNotBlank()) {
                        put("host", profile.host)
                    }
                    if (profile.xhttpMode.isNotBlank()) {
                        put("mode", profile.xhttpMode)
                    }
                })

                "httpupgrade" -> put("httpupgradeSettings", JSONObject().apply {
                    put("path", profile.path.ifBlank { "/" })
                    if (profile.host.isNotBlank()) {
                        put("host", profile.host)
                    }
                })

                "tcp" -> if (profile.headerType.equals("http", ignoreCase = true)) {
                    put("tcpSettings", JSONObject().apply {
                        put("header", JSONObject().apply {
                            put("type", "http")
                            put("request", JSONObject().apply {
                                put("path", JSONArray().put(profile.path.ifBlank { "/" }))
                                if (profile.host.isNotBlank()) {
                                    put("headers", JSONObject().apply {
                                        put("Host", JSONArray().put(profile.host))
                                    })
                                }
                            })
                        })
                    })
                }
            }
        }
    }

    private fun buildRouting(includeTunInbound: Boolean): JSONObject {
        val rules = JSONArray()

        // Explicit private CIDRs instead of geoip:private so no external geoip.dat is required
        rules.put(JSONObject().apply {
            put("type", "field")
            put("ip", JSONArray().apply {
                PRIVATE_CIDRS.forEach { put(it) }
            })
            put("outboundTag", "direct")
        })

        if (includeTunInbound) {
            rules.put(JSONObject().apply {
                put("type", "field")
                put("inboundTag", JSONArray().put("tun-in"))
                put("outboundTag", "proxy")
            })
        }

        return JSONObject().apply {
            put("domainStrategy", "IPIfNonMatch")
            put("rules", rules)
        }
    }
}
