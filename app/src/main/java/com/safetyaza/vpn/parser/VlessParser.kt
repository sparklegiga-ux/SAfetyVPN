package com.safetyaza.vpn.parser

import com.safetyaza.vpn.model.VlessConfig
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Base64

object VlessParser {

    fun parseVlessUri(raw: String): VlessConfig {
        val trimmed = raw.trim()
        require(trimmed.startsWith("vless://", ignoreCase = true)) {
            "Ключ должен начинаться с vless://"
        }

        val withoutScheme = trimmed.substring("vless://".length)
        val hashIndex = withoutScheme.indexOf('#')
        val rawFragment = if (hashIndex >= 0) withoutScheme.substring(hashIndex + 1) else ""
        val beforeFragment = if (hashIndex >= 0) withoutScheme.substring(0, hashIndex) else withoutScheme

        val queryIndex = beforeFragment.indexOf('?')
        val rawQuery = if (queryIndex >= 0) beforeFragment.substring(queryIndex + 1) else ""
        val authority = if (queryIndex >= 0) beforeFragment.substring(0, queryIndex) else beforeFragment

        val atIndex = authority.lastIndexOf('@')
        require(atIndex > 0 && atIndex < authority.lastIndex) {
            "Некорректный формат VLESS-ключа: ожидается uuid@host:port"
        }

        val uuid = decodeUrlComponent(authority.substring(0, atIndex)).trim()
        val hostPort = authority.substring(atIndex + 1).trim()
        require(uuid.isNotEmpty()) { "В ключе отсутствует UUID" }

        val (address, port) = parseHostPort(hostPort)
        require(address.isNotBlank()) { "В ключе отсутствует адрес сервера" }
        require(port in 1..65535) { "Некорректный порт сервера: $port" }

        val params = parseQueryParams(rawQuery)
        val remarkDecoded = decodeUrlComponent(rawFragment).trim()
        val remark = remarkDecoded.ifBlank { "$address:$port" }

        val security = params["security"].orEmpty().lowercase().ifBlank { "none" }
        val network = params["type"].orEmpty().lowercase().ifBlank { "tcp" }
        val publicKey = params["pbk"].orEmpty().trim()

        if (security == "reality" && publicKey.isBlank()) {
            throw IllegalArgumentException("В VLESS Reality ключе отсутствует параметр pbk (publicKey)")
        }

        val allowInsecureRaw = params["allowInsecure"].orEmpty().lowercase()
        val allowInsecure = allowInsecureRaw == "1" || allowInsecureRaw == "true"

        return VlessConfig(
            id = stableId(trimmed),
            remark = remark,
            rawUri = trimmed,
            uuid = uuid,
            address = address,
            port = port,
            encryption = params["encryption"].orEmpty().ifBlank { "none" },
            flow = params["flow"].orEmpty().trim(),
            network = network,
            security = security,
            sni = params["sni"].orEmpty().trim(),
            fingerprint = params["fp"].orEmpty().trim().ifBlank { "chrome" },
            publicKey = publicKey,
            shortId = params["sid"].orEmpty().trim(),
            spiderX = params["spx"].orEmpty().trim(),
            alpn = params["alpn"].orEmpty().trim(),
            allowInsecure = allowInsecure,
            path = params["path"].orEmpty().trim(),
            host = params["host"].orEmpty().trim(),
            headerType = params["headerType"].orEmpty().trim(),
            serviceName = params["serviceName"].orEmpty().trim(),
            grpcMode = params["mode"].orEmpty().trim(),
            authority = params["authority"].orEmpty().trim(),
            xhttpMode = params["mode"].orEmpty().trim()
        )
    }

    fun parseSubscriptionPayload(payload: String): List<VlessConfig> {
        val cleaned = payload.trim().removePrefix("\uFEFF")
        if (cleaned.isEmpty()) return emptyList()

        val candidates = if (cleaned.contains("vless://", ignoreCase = true)) {
            cleaned
        } else {
            decodeBase64Payload(cleaned)
        }

        val results = mutableListOf<VlessConfig>()
        val seenIds = mutableSetOf<String>()

        candidates
            .lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("vless://", ignoreCase = true) }
            .forEach { line ->
                runCatching { parseVlessUri(line) }
                    .getOrNull()
                    ?.let { config ->
                        if (seenIds.add(config.id)) {
                            results.add(config)
                        }
                    }
            }

        return results
    }

    private fun parseHostPort(hostPort: String): Pair<String, Int> {
        if (hostPort.startsWith("[")) {
            val closeBracket = hostPort.indexOf(']')
            require(closeBracket > 1) { "Некорректный IPv6-адрес сервера" }
            val host = hostPort.substring(1, closeBracket)
            val rest = hostPort.substring(closeBracket + 1)
            require(rest.startsWith(":")) { "В ключе не указан порт сервера" }
            val port = rest.substring(1).toIntOrNull()
                ?: throw IllegalArgumentException("Некорректный порт сервера")
            return host to port
        }

        val colonIndex = hostPort.lastIndexOf(':')
        require(colonIndex > 0 && colonIndex < hostPort.lastIndex) {
            "В ключе не указан порт сервера"
        }
        val host = hostPort.substring(0, colonIndex).trim()
        val port = hostPort.substring(colonIndex + 1).trim().toIntOrNull()
            ?: throw IllegalArgumentException("Некорректный порт сервера")
        return host to port
    }

    private fun parseQueryParams(rawQuery: String): Map<String, String> {
        if (rawQuery.isBlank()) return emptyMap()
        val map = LinkedHashMap<String, String>()
        for (pair in rawQuery.split('&')) {
            if (pair.isBlank()) continue
            val eqIndex = pair.indexOf('=')
            if (eqIndex <= 0) continue
            val key = decodeUrlComponent(pair.substring(0, eqIndex)).trim()
            val value = decodeUrlComponent(pair.substring(eqIndex + 1))
            if (key.isNotEmpty()) {
                map[key] = value
            }
        }
        return map
    }

    private fun decodeUrlComponent(input: String): String {
        if (input.isEmpty()) return ""
        return runCatching {
            // Preserve literal '+' signs (common in base64 Reality keys / query values)
            val safe = input.replace("+", "%2B")
            URLDecoder.decode(safe, StandardCharsets.UTF_8.name())
        }.getOrDefault(input)
    }

    private fun decodeBase64Payload(raw: String): String {
        val compact = raw.replace("\\s+".toRegex(), "")
        val padded = when (compact.length % 4) {
            2 -> "$compact=="
            3 -> "$compact="
            else -> compact
        }

        val decodedBytes = runCatching {
            Base64.getDecoder().decode(padded)
        }.recoverCatching {
            Base64.getUrlDecoder().decode(padded)
        }.getOrElse {
            throw IllegalArgumentException("Не удалось декодировать подписку (ожидается список vless:// или Base64)")
        }

        return String(decodedBytes, StandardCharsets.UTF_8)
    }

    private fun stableId(uri: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(uri.toByteArray(StandardCharsets.UTF_8))
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }
}
