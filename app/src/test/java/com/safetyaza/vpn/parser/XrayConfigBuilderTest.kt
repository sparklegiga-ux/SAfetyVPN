package com.safetyaza.vpn.parser

import com.safetyaza.vpn.model.VlessConfig
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class XrayConfigBuilderTest {

    private val realityProfile = VlessConfig(
        id = "test-1",
        remark = "DE Reality",
        rawUri = "vless://...",
        uuid = "11111111-2222-3333-4444-555555555555",
        address = "de.example.com",
        port = 443,
        encryption = "none",
        flow = "xtls-rprx-vision",
        network = "tcp",
        security = "reality",
        sni = "www.microsoft.com",
        fingerprint = "chrome",
        publicKey = "PublicKey123",
        shortId = "abcd1234",
        spiderX = "/"
    )

    @Test
    fun buildFullConfigIncludesTunAndRealityAndNoGeoip() {
        val jsonText = XrayConfigBuilder.buildXrayConfig(realityProfile, includeTunInbound = true)
        val root = JSONObject(jsonText)

        val inbounds = root.getJSONArray("inbounds")
        assertEquals(1, inbounds.length())
        val tun = inbounds.getJSONObject(0)
        assertEquals("tun", tun.getString("protocol"))
        assertEquals(1500, tun.getJSONObject("settings").getInt("MTU"))
        assertTrue(tun.getJSONObject("sniffing").getBoolean("enabled"))

        val proxy = root.getJSONArray("outbounds").getJSONObject(0)
        assertEquals("vless", proxy.getString("protocol"))
        val reality = proxy.getJSONObject("streamSettings").getJSONObject("realitySettings")
        assertEquals("PublicKey123", reality.getString("publicKey"))
        assertEquals("abcd1234", reality.getString("shortId"))
        assertEquals("www.microsoft.com", reality.getString("serverName"))

        val routingText = root.getJSONObject("routing").toString()
        assertFalse("Routing must not depend on external geoip.dat", routingText.contains("geoip:"))
        assertTrue(routingText.contains("192.168.0.0/16"))
    }

    @Test
    fun buildPingConfigHasNoTunInbound() {
        val jsonText = XrayConfigBuilder.buildXrayConfig(realityProfile, includeTunInbound = false)
        val root = JSONObject(jsonText)

        assertEquals(0, root.getJSONArray("inbounds").length())
        assertEquals("vless", root.getJSONArray("outbounds").getJSONObject(0).getString("protocol"))
    }
}
