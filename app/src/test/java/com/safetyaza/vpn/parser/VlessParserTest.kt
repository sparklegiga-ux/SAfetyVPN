package com.safetyaza.vpn.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class VlessParserTest {

    @Test
    fun parseRealityUriWithCyrillicRemark() {
        val uri = "vless://11111111-2222-3333-4444-555555555555@example.com:443" +
            "?type=tcp&security=reality&pbk=AbCdEfGhIjKlMnOpQrStUvWxYz0123456789abcde" +
            "&fp=chrome&sni=www.cloudflare.com&sid=a1b2c3d4&spx=%2F&flow=xtls-rprx-vision" +
            "#%D0%9D%D0%B8%D0%B4%D0%B5%D1%80%D0%BB%D0%B0%D0%BD%D0%B4%D1%8B%201"

        val config = VlessParser.parseVlessUri(uri)

        assertEquals("11111111-2222-3333-4444-555555555555", config.uuid)
        assertEquals("example.com", config.address)
        assertEquals(443, config.port)
        assertEquals("tcp", config.network)
        assertEquals("reality", config.security)
        assertEquals("xtls-rprx-vision", config.flow)
        assertEquals("www.cloudflare.com", config.sni)
        assertEquals("chrome", config.fingerprint)
        assertEquals("AbCdEfGhIjKlMnOpQrStUvWxYz0123456789abcde", config.publicKey)
        assertEquals("a1b2c3d4", config.shortId)
        assertEquals("/", config.spiderX)
        assertEquals("Нидерланды 1", config.remark)
    }

    @Test
    fun parseWebSocketTlsUri() {
        val uri = "vless://aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee@ws.example.org:8443" +
            "?type=ws&security=tls&sni=cdn.example.org&host=cdn.example.org&path=%2Fvless-ws&alpn=h2,http/1.1" +
            "#WS-Server"

        val config = VlessParser.parseVlessUri(uri)

        assertEquals("ws", config.network)
        assertEquals("tls", config.security)
        assertEquals("cdn.example.org", config.sni)
        assertEquals("cdn.example.org", config.host)
        assertEquals("/vless-ws", config.path)
        assertEquals("h2,http/1.1", config.alpn)
        assertEquals("WS-Server", config.remark)
    }

    @Test
    fun parseBase64SubscriptionWithoutPadding() {
        val raw = listOf(
            "vless://11111111-2222-3333-4444-555555555555@one.example.com:443?type=tcp&security=reality&pbk=key1&sni=s.com#One",
            "vmess://ignored-protocol",
            "vless://99999999-8888-7777-6666-555555555555@two.example.com:443?type=ws&security=tls&sni=two.example.com#Two"
        ).joinToString("\n")

        val base64NoPadding = Base64.getEncoder()
            .withoutPadding()
            .encodeToString(raw.toByteArray(Charsets.UTF_8))

        val parsed = VlessParser.parseSubscriptionPayload(base64NoPadding)

        assertEquals(2, parsed.size)
        assertEquals("One", parsed[0].remark)
        assertEquals("Two", parsed[1].remark)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectRealityUriWithoutPublicKey() {
        VlessParser.parseVlessUri(
            "vless://11111111-2222-3333-4444-555555555555@example.com:443?type=tcp&security=reality&sni=cloudflare.com#Bad"
        )
    }

    @Test
    fun parseIpv6Host() {
        val uri = "vless://11111111-2222-3333-4444-555555555555@[2001:db8::1]:443?security=none#IPv6"
        val config = VlessParser.parseVlessUri(uri)

        assertEquals("2001:db8::1", config.address)
        assertEquals(443, config.port)
        assertTrue(config.remark == "IPv6")
    }
}
