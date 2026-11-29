# AirLampa Android — 0.1.1

Experimental independent Android TV APK (ru.airlampa.tv). Modified GPL-2.0 Lampa web core packaged inside the APK. Newly implemented shell uses Android System WebView with standard editable fields. Browser mode does not implement AndroidJS native APIs; external players, native network requests, HTTP-only services and some plugins may be incompatible. No video sources are preinstalled. TLS validation remains enabled. Device testing pending. Release builds require the same permanent signing key across versions. Do not install the earlier debug-signed test APK if you want in-place upgrades.

The release includes the corresponding patched Lampa source. Android shell source is in this repository.

## Release signing

Create a PKCS12 keystore locally, alias airlampa, using keytool. Store its base64 in repository Actions secret AIRLAMPA_KEYSTORE_BASE64 and its password in AIRLAMPA_KEYSTORE_PASSWORD. Never commit or share the keystore. Keep an encrypted backup. Run the Actions workflow after setting both secrets. Each subsequent published version must increment versionCode and use this same key.
