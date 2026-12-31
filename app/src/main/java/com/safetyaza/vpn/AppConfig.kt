package com.safetyaza.vpn

object AppConfig {
    const val APP_NAME = "SafetyAzaVPN"

    // Замени на ссылку своего Telegram-бота
    const val TELEGRAM_BOT_URL = "https://t.me/ТВОЙ_БОТ"

    const val PING_TEST_URL = "https://www.gstatic.com/generate_204"
    const val PING_TIMEOUT_SEC = 10L
    const val VPN_MTU = 1500
    const val TUN_ADDRESS = "10.10.14.1"
    const val TUN_PREFIX = 24
    const val DNS_PRIMARY = "1.1.1.1"
    const val DNS_SECONDARY = "8.8.8.8"
}
