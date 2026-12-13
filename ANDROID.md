# Lampa Android — 0.3.3

Experimental independent Android TV APK (ru.airlampa.tv). Modified GPL-2.0 Lampa web core packaged inside the APK. Newly implemented shell uses Android System WebView with standard editable fields. Browser mode does not implement AndroidJS native APIs; external players, native network requests, HTTP-only services and some plugins may be incompatible. No video sources are preinstalled. TLS validation remains enabled. Device testing pending. Release builds require the same permanent signing key across versions. Do not install the earlier debug-signed test APK if you want in-place upgrades.

The release includes the corresponding patched Lampa source. Android shell source is in this repository.

## Release signing

Create a PKCS12 keystore locally, alias airlampa, using keytool. Store its base64 in repository Actions secret AIRLAMPA_KEYSTORE_BASE64 and its password in AIRLAMPA_KEYSTORE_PASSWORD. Never commit or share the keystore. Keep an encrypted backup. Run the Actions workflow after setting both secrets. Each subsequent published version must increment versionCode and use this same key.

## Player advertising

Settings → Interface → Блокировка рекламы is on by default. Suppresses Lampa player prerolls (including plugin vast_url), banner ads (including vast_banner), and ad-catalog requests while enabled. Disabling restores the normal player advertising path; restart the app to reload ad inventory. Does not modify third-party plugins or filter video CDN/network requests. Ads embedded in video or implemented independently by a plugin are not covered. Real-device playback is not yet verified.

## Local diagnostics

Settings → Interface → Диагностика сети, or remote MENU. Reproduce a failure first, then open the screen. It keeps at most 60 recent sanitized events in memory; clearing or restarting removes them. Reports WebView HTTP and network errors, explicit console CORS/mixed-content warnings, fetch/XHR outcomes and HTML media error codes. Status 0 or a failed fetch alone is not proof of CORS. Optional HTTPS HEAD probes of fixed public endpoints test basic reachability only; no cookies, request credentials, full URLs, query parameters, bodies or stream links are collected. Unknown hosts are grouped as OTHER, not printed. No security policies or network routes are changed. No report is uploaded. Device testing pending.


### Updates (0.1.4+)
Open Settings → Interface → Обновления AirLampa. Startup checks are enabled by default; they can be disabled in the same dialog. Only stable releases from this repository are accepted. APK size, SHA-256, package name, version code and signing certificate are verified before launching the Android installer. Android may require permission to install unknown apps and always retains installation control. No repository credentials are embedded. DNS and proxy root probes are diagnostic only; TLS validation remains enabled; see 0.1.7 local HTTP exception below.

### VLC (0.1.6+)
Settings → Player → Player: select VLC (Android) for ordinary online video. The internal player remains the default. AirLampa hands the original HTTP(S) media URL to the installed org.videolan.vlc app after user confirmation; it does not rewrite URLs, forward credentials or disable web security. VLC playback status and progress are not available to AirLampa. IPTV, torrents and YouTube routing are unchanged. A rejected upstream URL or a source requiring additional headers may still fail. Device testing pending.

0.1.6: removed the browser-mode visibility restriction from the online player selector only.

### Local TorrServer (0.1.7; historical HTTP restriction superseded by 0.3.3)
Android network security denies cleartext by default and allows only loopback hosts. WebView permits mixed content to support the local server, but its request interception rejects HTTP URLs except localhost or 127.0.0.1 on port 8090. CORS and certificate verification remain enabled. Settings → TorrServer → main URL: http://127.0.0.1:8090. A bare loopback address with port 8090 is normalized to HTTP. The diagnostics probe requests /echo directly, with no proxy and no redirects. VLC selection is available for torrents, defaulting to VLC for new settings; existing player preferences are kept. Server API and actual playback still require device testing. Android network security configuration applies on supported Android versions (API 24+); the app's request interception remains active.

### Android client mode (0.2.0)
Platform reports Android only when the origin-scoped WebMessageListener bridge is installed. Native compatibility facade provides actual app version, VLC handoff, exit, voice search, browser handoff, player reset and local TorrServer HTTP requests. The built-in TorrServer client is selected for AirLampa (no external magnet intent). Remote API requests still use WebView with ordinary server access rules; there is no unrestricted native network proxy or fake official client identity. A native HEAD probe of the Jackett host is diagnostic only, not an API test. Home-screen channels, external-player progress synchronization and unsupported upstream APIs are not implemented. Device testing pending.

### HTTP diagnostics (0.2.1)
HTTP error callbacks report method, fixed endpoint category, status, CORS allow-origin classification and presence of an authentication challenge. Request headers may be incomplete in WebView; NOT_SEEN is not proof that a header was absent on the wire. Native and JavaScript bridge readiness remain visible after clearing the log. Both Jackett host roots are probed with HEAD; these are not search API tests. No request replay, access-control bypass, or network policy changes. No raw paths, query parameters, credentials, header values or bodies are stored.

### TV performance (0.2.2)
Applies a one-time local performance profile to existing and new installs: disables visual animations, glass and dynamic backgrounds; uses w200 poster thumbnails, two retained pages, and keeps off-screen hiding enabled. Aerial video screensaver is switched to Nature only if Aerial was selected; enabled/disabled screensaver state is preserved. Individual settings remain editable; the profile is not reapplied at later starts. Lazy-loads bokeh only for complex backgrounds, shrinks hidden background canvases to 1x1, releases cached background images, and bounds active background cache to six images. Reduces console entry limits to 100/60 and avoids duplicate object decoding. Network, playback, plugins, updater and user content are not changed. Actual device performance not benchmarked.

### VLC handoff (0.2.3)
The Android bridge is the primary playback handoff; the custom URL scheme is only a fallback when no bridge is available. Explicit Android/VLC selection takes precedence over the stored player choice, and the one-shot choice is cleared after dispatch. Local TorrServer preload links are converted to play links. Android first tries ACTION_VIEW with video/* and, if no matching activity exists, ACTION_VIEW with URI alone, both restricted to VLC. A confirmation dialog is retained; launch and activity-return events are recorded, without storing media URLs. Android activity return is not proof of successful playback. Device testing pending.

### Local playback via TorrServe (0.2.4)
For an existing local HTTP /stream URL with a valid hash and file index, the confirmation dialog now offers delegation to the installed TorrServe app (default button) or direct VLC. Delegation uses TorrServe's exported PlayActivity with hash, fileIndex and action=play; no new magnet link or external search is performed. TorrServe uses its own configured player. The direct local VLC intent uses FLAG_ACTIVITY_NEW_TASK and startActivity rather than startActivityForResult, matching the launch pattern in the TorrServe client. Local localhost stream addresses are normalized to 127.0.0.1 for direct playback. Other media retains previous VLC behavior. No new services or permissions. Compatibility with the installed TorrServe version and playback remain device-test requirements.

### Direct local VLC (0.2.5)
Supersedes the local selection dialog from 0.2.4. Valid existing local TorrServer stream selections go straight to the same launchVlc method that was confirmed working in 0.2.4. The unused TorrServe delegation is removed. Nonlocal URLs and URLs that do not match the validated local stream selection retain their confirmation dialog. Existing player preferences, playback flags, network and optimization settings are unchanged. Device testing pending.

### TV design (0.3.0)
Visible Android app name is Lampa. Existing package, signing key, update asset filename, bridge identifiers and installed settings are retained. The new launcher icon and generated 320x180 banner use the approved lamp artwork. Native TV theme adds top-level navigation using existing menu handlers; the legacy sidebar remains reachable as a fallback for extensions and secondary sections. The compact home uses existing provider endpoints; optional plugin content rows and parental restrictions are preserved. Cards use landscape artwork where supported by data, a static navy theme, and a simple focus outline. Movie detail keeps original play/provider handling and adds shortcut buttons to existing torrent/trailer actions when available. No playback code changed. Actual remote navigation and rendering require a device test; not a pixel-perfect rendering of the concept.

### TV cleanup (0.3.1)
The TV sidebar is removed from layout regardless of old menu preferences. The existing menu opens as a modal from the logo or the left navigation edge; no secondary section is lost. History uses the original protected menu action and supports both local and cloud history. The header hides the repeated section title when a tab is selected, while retaining titles for other screens. Shots/Shorts standalone plugin URLs are excluded from startup, manual addition, and common script loaders; known local entries are removed, bundled Shots startup is disabled, and menu/content-row registration guards suppress Shots UI from alternate plugin loaders. Arbitrary third-party code embedding Shots under unrelated names is not guaranteed to be disabled. No playback changes. Device testing pending.

### Startup branding (0.3.2)
Replaces the old upstream welcome.jpg startup background with the same locally packaged lamp image used in the current header and launcher, with Lampa text on a dark navy background. The static splash is present in the initial HTML, before the app initializes. Existing loading progress, startup sequence, package, and VLC are unchanged. The native WebView initial background matches the splash. Device rendering not yet verified.

### HTTP compatibility (0.3.3)
Android allows cleartext HTTP; WebView no longer rejects non-loopback HTTP requests. Mixed-content mode is retained. Explicit HTTP URLs are preserved by the native app's URL helpers; the default protocol remains HTTPS. External top-level HTTP(S) links are handed to the browser, not loaded into the privileged page. TLS verification, CORS, signed updates, VLC and native TorrServer endpoint restrictions are unchanged. HTTP exposes traffic to interception and modification, including executable scripts. Use trusted HTTPS sources for credentials and plugins. Server restrictions and browser policies still apply. Device testing pending.
