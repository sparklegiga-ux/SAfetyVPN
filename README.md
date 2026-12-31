# SafetyAzaVPN

Нативный Android VPN-клиент для работы с серверами **3X-UI** (VLESS + Reality / TLS / WS / gRPC / XHTTP) на базе готового ядра **Xray-core** ([2dust/AndroidLibXrayLite](https://github.com/2dust/AndroidLibXrayLite)).

## Возможности MVP

- Минималистичная тёмная тема (Jetpack Compose + Material 3).
- Крупная кнопка «Подключить / Отключить» с индикацией статуса (**Отключён / Подключение / Подключён**).
- Отображение текущего **пинга** (нажмите на карточку, чтобы измерить) и **таймера сессии**.
- Импорт **Subscription URL** из 3X-UI (в том числе Base64) и одиночных ключей `vless://...`.
- Кнопка «Вставить ключ из буфера обмена», ручной ввод, переключение между серверами из подписки и обновление подписки.
- Кнопка «Получить ключ / Продлить» с переходом в Telegram-бот.
- Системное разрешение Android `VpnService`, работа в фоне через Foreground Service с постоянным уведомлением и кнопкой «Отключить».
- Исключение самого приложения из VPN-туннеля (`addDisallowedApplication(packageName)`) во избежание петли трафика.

## Где поменять ссылку на Telegram-бота

Откройте `app/src/main/java/com/safetyaza/vpn/AppConfig.kt` и замените:

```kotlin
const val TELEGRAM_BOT_URL = "https://t.me/ТВОЙ_БОТ"
```

## Сборка APK через GitHub Actions

1. Создайте репозиторий на GitHub и запушьте содержимое этой папки в ветку `main`.
2. Откройте вкладку **Actions** → **Build SafetyAzaVPN APK** (сборка запустится автоматически при push, либо нажмите **Run workflow**).
3. Workflow сам скачает `libv2ray.aar` из `2dust/AndroidLibXrayLite`, прогонит unit-тесты, подпишет и соберёт `app-release.apk`.
4. Скачайте готовый артефакт **`SafetyAzaVPN-release-apk`**.

## Свой релизный ключ (постоянная подпись)

Если GitHub Secrets не заданы, workflow создаёт временный ключ только для теста. Для постоянной подписи (чтобы обновления ставились поверх старой версии):

```bash
keytool -genkeypair -v -keystore safetyaza-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias safetyaza
```

Затем добавьте в **Settings → Secrets and variables → Actions** секреты:
- `KEYSTORE_BASE64` — содержимое `safetyaza-release.jks` в Base64
- `KEYSTORE_PASSWORD` — пароль keystore
- `KEY_ALIAS` — `safetyaza`
- `KEY_PASSWORD` — пароль ключа
