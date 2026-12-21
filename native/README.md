# PlayDeck Android release candidate

This release keeps the existing 15 game deployments and the original Sketchware package `com.my.newproject59`. The native host uses one long-lived hub WebView and at most one active game WebView. It creates no user account or backend session. The first launch of a game begins a single-file-at-a-time background save; other games are not automatically downloaded. Requests for the active game use the same verified content-addressed cache. On later plays a complete saved game can start locally, with no game asset download. Cache budget: 350 MiB; only confirmed files count as ready. Download progress, Wi-Fi preference and removal are exposed in the hub. Local progress is isolated by game origin.

Native ads use Google's demo application/unit IDs only. Banner on the hub, interstitial only on game changes after the first five minutes, at least three changes and three minutes between full-screen ads, with a five-minute rewarded cooldown. Offline or unavailable ads never block gameplay. App-open is attempted on every fifth cold launch only if already ready within two seconds. User-selected rewarded ads or coins may extend Bhakti Gems and Vrindavan Dash; the 13 exported Construct titles do not yet have verified revive hooks. The native coin wallet remains local and has no cash value.

Optional local reminders run within Android's inexact scheduling limits and adapt to the preferred play hour. No user data is sent to a personalization server. HTTPS links use /play.html?game=gems (etc.); register the actual signing SHA-256 in /.well-known/assetlinks.json before expecting verified App Links. The custom playdeck://play/gems scheme and web fallback do not require this file.

## Release verification
- Catalog contains 15 games, hashes/lengths generated from checked-out release files; 36 critical game files matched GitHub.
- SWB ZIP archive, Java syntax and embedded JavaScript syntax verified locally.
- Full Android build, device tests, ad fill, offline replay, and load testing remain release gates. SketchwareX must have the current compatible Google Mobile Ads library selected. Do not replace test IDs until signed release testing and consent/privacy setup are complete.
- Hosting demand is driven by initial/new downloads, even with local replay; CDN quotas and bandwidth still apply. No unlimited-traffic or zero-cost guarantee.

## Source layout
`catalog.json` is the live offline manifest. `java/` is the native implementation; `adapters/` contains hash-gated game patches. `make_hub.py` generates the native hub from the root site index. The SWB is the importable test candidate delivered separately. The web hub remains usable independently.
