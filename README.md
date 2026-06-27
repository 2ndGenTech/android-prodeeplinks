# ProDeepLinks Android

Native Android library (Kotlin) for **ProDeepLinks** — deferred deep linking, attribution param handling, and MMP event tracking.

Companion to the [rn-prodeeplinks](https://github.com/2ndGenTech/rn-prodeeplinks) React Native package and [ios-prodeeplinks](https://github.com/2ndGenTech/ios-prodeeplinks) — same API backend at `api.prodeeplinks.com`.

> **API key required**: Get your API key from [prodeeplinks.com](https://prodeeplinks.com/signup).

> **Version**: `0.2.0`

## Features

- Deep link resolution (OS URL first, then fingerprint match)
- Attribution param extraction (`clickId`, `pdlSessionId`, UTMs) on launch and warm-start links
- MMP event tracking (`/v1/mmp/events`, batch, conversions, attribution)
- Deferred fingerprint matching (public endpoint, no auth header)
- Kotlin coroutines / minSdk 21

## Requirements

- Android API 21+ (Android 5.0)
- Kotlin 2.0+
- Android Gradle Plugin 8.7+

## Installation

### JitPack (recommended)

Add JitPack to your root `settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
    }
}
```

Add the dependency in your app `build.gradle.kts`:

```kotlin
dependencies {
    implementation("com.github.2ndGenTech:android-prodeeplinks:0.2.0")
}
```

### Local module

Clone this repo and include the `prodeeplinks` module in `settings.gradle.kts`:

```kotlin
include(":prodeeplinks")
project(":prodeeplinks").projectDir = file("../android-prodeeplinks/prodeeplinks")
```

```kotlin
dependencies {
    implementation(project(":prodeeplinks"))
}
```

## Quick start

```kotlin
import com.prodeeplinks.sdk.InitConfig
import com.prodeeplinks.sdk.ProDeepLinksSDK
import com.prodeeplinks.sdk.TrackPurchasePayload
import kotlinx.coroutines.launch

// In your Activity or Application (coroutine scope)
lifecycleScope.launch {
    // 1. Capture launch intent data URI before init (see below)
    // intent?.data?.toString()?.let { ProDeepLinksSDK.setLaunchUrl(it) }

    // 2. Initialize
    val initResult = ProDeepLinksSDK.initialize(
        context = applicationContext,
        apiKey = "your-api-key",
    )
    if (!initResult.success) {
        Log.e("ProDeepLink", initResult.error ?: "Init failed")
        return@launch
    }

    // 3. Session from backend app_open layer
    ProDeepLinksSDK.updateSessionId(sessionIdFromBackend)

    // 4. Resolve deep link
    val link = ProDeepLinksSDK.getDeepLink()
    if (link.success && link.url != null) {
        Log.d("ProDeepLink", "Deep link: ${link.url}")
    }

    // 5. After login
    ProDeepLinksSDK.setCustomerUserId("user_42")

    // 6. Purchase
    ProDeepLinksSDK.trackPurchase(
        TrackPurchasePayload(
            revenue = 29.99,
            currency = "USD",
            orderId = "order_123",
            productId = "prod_annual",
        )
    )
}
```

## Capture launch URL (App Links / deep links)

Pass the URI that opened your app from your `Activity`:

```kotlin
override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    intent?.data?.let { ProDeepLinksSDK.setLaunchUrl(it) }
}

override fun onNewIntent(intent: Intent?) {
    super.onNewIntent(intent)
    intent?.data?.let { ProDeepLinksSDK.setLaunchUrl(it) }
}
```

Call `setLaunchUrl` before or after `initialize()` — attribution params are parsed when the URL is stored.

## Deep link resolution flow

On `initialize()`:

1. Validates API key format locally
2. Collects and caches device fingerprint
3. Parses stored launch URL for `clickId`, `pdlSessionId`, and UTM params
4. Runs deferred fingerprint match in parallel when no URL is present

On `getDeepLink()`:

1. Returns cached URL if already resolved
2. Falls back to stored launch URL (from `setLaunchUrl`)
3. Falls back to `POST /custom-deep-link/fingerprint/match` (public, no auth)

## App launch (`app_open`) — backend responsibility

This SDK **does not** send `app_open` on launch or foreground. That is handled by your **backend / native MMP layer**.

When your backend returns a `sessionId` from its `app_open` handling:

```kotlin
ProDeepLinksSDK.updateSessionId(sessionId)
```

## API reference

| Method | Description |
|--------|-------------|
| `initialize(context, config)` | Initialize with API key |
| `setLaunchUrl(url)` | Store cold/warm-start deep link URL |
| `getDeepLink(onUrl?)` | Resolve deep link URL |
| `updateSessionId(id)` | Set MMP session from backend |
| `setCustomerUserId(id)` | Set user ID + send `login` event |
| `trackAnalyticsEvent(event)` | Track custom/MMP events |
| `trackPurchase(payload)` | Purchase event + conversion |
| `trackConversion(payload)` | Send conversion |
| `getAttribution(conversionId)` | Fetch attribution |
| `flush()` | Flush batched events |
| `isReady()` / `reset()` | SDK state helpers |

Auth uses the `x-api-key` header for `/v1/mmp/*` endpoints. Fingerprint match is public (no auth).

## Project structure

```
android-prodeeplinks/
├── prodeeplinks/               # Android library module (AAR)
│   └── src/main/java/com/prodeeplinks/sdk/
│       ├── ProDeepLinksSDK.kt
│       ├── ApiClient.kt
│       ├── FingerprintCollector.kt
│       ├── LicenseValidator.kt
│       ├── DeepLinkParams.kt
│       ├── EventPayload.kt
│       └── Models.kt
├── build.gradle.kts
└── settings.gradle.kts
```

## App Links setup

The SDK reads launch URLs you pass in via `setLaunchUrl` — it does not configure Android App Links for you. Add intent filters and host your `assetlinks.json` on your domain.

## Support

- Portal: [prodeeplinks.com/signup](https://prodeeplinks.com/signup)
- React Native SDK: [rn-prodeeplinks](https://github.com/2ndGenTech/rn-prodeeplinks)
- iOS SDK: [ios-prodeeplinks](https://github.com/2ndGenTech/ios-prodeeplinks)

## License

Proprietary software. Requires a valid API key from the ProDeepLinks portal.
