# Liquid Cast v1.1
Android casting app with Google Cast, local media relay, browser media detection, Android system mirroring, X Live, and Live TV directory. Roku requires the separate experimental receiver. Compatible media only; protected streams may not play. Build the debug APK via GitHub Actions. Device playback is not yet verified.

## v1.3 Direct X Cast
Public-post resolver and LAN MP4 proxy adapted from [XCast](https://github.com/LinkofHyrule89/XCast) (MIT; included license). Share or paste a public X post, choose a quality and cast. No login cookies are transmitted. Third-party lookup services receive public post IDs. Private/login-only media, HLS and active broadcasts are not supported by this new direct MP4 route. Use permitted screen mirroring or browser playback instead.

## v1.4 Torrent Cast (experimental)
Search Internet Archive items with Creative Commons license metadata, or import magnet and .torrent files for media you are authorized to share. The libtorrent4j engine prioritizes the selected media and serves verified pieces through the token-scoped HTTP relay. Playback uses Android VideoView or Google Cast / experimental Roku receiver. Peers can see your IP and receive uploaded pieces. Temporary data is cleared when stopped. See included license notices. Physical-device validation is required.

## v1.5 Liquid Cinema
Title-first movie/TV discovery; country-specific streaming-service catalog via TMDB/JustWatch with user-supplied API Read Access Token. Provider listings are metadata, not playback authorization. Browse pages, search within service, show seasons and episodes. Open-license Internet Archive torrent search and user imports use existing engine; downloads saved to app-private library after verified pieces complete. No unlicensed sources bundled. Phone/TV format compatibility and end-to-end playback need hardware testing.

## v1.6 No account cinema catalog
Removes TMDB credentials, including any previously stored token. Uses the public, undocumented JustWatch GraphQL catalog query patterns adapted from MIT-licensed simple-justwatch-js; no signup, key or user authentication. Service selection has built-in fallback choices, and public JustWatch provider pages are always available as a browser fallback. Unofficial endpoint may change or deny access; do not bypass controls. Catalog listings do not convey playback rights. Existing authorized torrent and download features are unchanged.

## v1.7 Cinema search & refreshed interface
Parallel source search with Internet Archive and Wikimedia Commons, optional user-provided keyless HTTPS Torznab endpoints, source failures and deduplication, direct media vs peer-dependent torrent options. Archive file availability is checked on request; not every catalog item publishes playable media. No all-torrents guarantee or unauthorized index bundle. Design references [TorrentSearch](https://github.com/prajwalch/TorrentSearch) (MIT); independent Java implementation with existing libtorrent4j. Rounded global controls, feature tiles, persistent bottom navigation, playback cleanup. Android only; device verification required.

## v1.8 Torrent web discovery and import
Adds explicit TorrentSeeker web search and FMHY reference directory in Cinema, including title and episode shortcuts. These are browser links, not scraped or API-indexed native results; no direct indexing adapters for third-party sites added. Supports user-initiated magnet links from the in-app browser, Android magnet intents, and shared .torrent content files; unified Stream/Cast/Download action picker. No account is required by Liquid Cast, and third-party site behavior is independent. Authorized sharing only. No claim of instant torrent playback.

## v1.9 Downloads
Dedicated My downloads page shows selected-file progress, pause/resume/cancel and completed files with local playback/cast/delete actions. Magnet/file imports offer Download movie / episode and Download completely, then cast. Files are copied only after all selected pieces verify; saved data survives cache cleanup but not uninstall. One active torrent at a time; no process-death resume or guaranteed background execution. Existing generic torrent imports are for authorized media. No new unauthorized index adapters bundled. Device and network testing pending.

## v2.0 X in-app browsing
Removes Chrome/Android app handoff for X search and routes X links through a dedicated HTTPS WebView, blocking external intent schemes. User-selected public post URLs resolve through existing public MP4 lookup. Adds visible-post picker and phone playback with cast action. X may restrict web access or require its own account; live broadcasts and protected videos are not guaranteed. Official API length filtering remains optional. Device testing pending.

## v2.1 X public-index discovery
Default search is now a public web index (Google or DuckDuckGo) restricted to X status links. The dedicated in-app browser intercepts direct and recognized search redirect URLs, validates HTTPS host/path, resolves public MP4s through existing code, and never launches another app. Native X website search is separate. This does not offer a comprehensive or exact-date search of all X posts; web search can require verification, and live-only or protected content is not supported by the public MP4 resolver. Version is visible on home. Real-device search and playback remain to be tested.

## v2.2 native selected-source search and download corrections
Torrent search no longer redirects to web directories or silently substitutes unrelated indexes. It queries configured authorized Torznab endpoints natively and reports source-specific failures. No new index adapters are bundled. Download-only jobs move the verified file to the private library without a second full copy; no Wi-Fi requirement for downloading, loopback relay for local playback. Casting still requires a LAN connection; if the relay was started in loopback mode, restart it after joining Wi-Fi. Existing X v2.1 routing tests retained. Real-device end-to-end tests pending.

## v2.3 native feed and public X results
Configured authorized Torznab feeds support both magnet and HTTPS .torrent enclosures with source data and deduplication. Remote .torrent metadata is retrieved internally on explicit user action; no external app. Magnet metadata and download use the same native handle, preserving peer and tracker state. X public-index results are resolved into native playable-video cards, with duration filtering on returned metadata and an in-app web fallback; source may reject requests and coverage is incomplete. No unauthorized commercial-media index adapters or credentials are bundled. Fixture tests cover feed parsing, URL restrictions and X MP4 resolution; they do not establish real-device download or cast performance.

## v2.4 Source picker
Suggested sources list puts the optional, built-in Internet Archive connector first (not enabled automatically); existing authorized custom HTTPS Torznab endpoints can be selected/deselected, copied, tested and saved. Disabled entries remain saved for later use. Searches honor only enabled providers, no automatic fallback to unrelated sources. Requested TorrentSeeker/FMHY/1337x/YTS/EZTV/NYAA are listed for status only, not represented as supported adapters. No new unauthorized index integrations. Live source/phone testing pending.

## v2.5 Simplified manual torrent workflow
Cinema now exposes a paste-link download screen, clipboard paste, HTTPS .torrent retrieval, local torrent-file picker, completed downloads and Play/Cast actions. The six requested website homepages are reference bookmarks only, opened in the browser at the user's request; domains may change. No native scraping, automatic search or automatic import from the sites. Only use authorized content. Native source configuration is no longer required by the manual download UI. X and other features unchanged. Physical-device transfer/casting verification pending.

## v2.6 Simple torrent download and Cinema library
Torrent screen has paste link, choose .torrent file, one Download action, existing website bookmarks, and Cinema. File selection fills the form without launching an action menu. Downloading a single media file starts automatically; multi-file torrents require media selection. Shared magnets and torrent files populate the same form. Cinema opens directly to the active download and completed local media with Play and Cast buttons; streaming-service catalogs are accessible separately. No source settings needed. One active transfer at a time. Physical-device testing remains pending.

## v2.7 X broadcast playback
Recognizes HTTPS /i/broadcasts/ links separately from numeric posts. Public guest broadcast metadata/stream lookup uses X's public web client flow as documented by the yt-dlp TwitterBroadcastIE implementation (https://github.com/yt-dlp/yt-dlp/blob/master/yt_dlp/extractor/twitter.py). Stops on guest access refusal, unavailable replay or unrecognized playlist host; does not bypass restrictions. Verifies public HLS playlist response, plays via Media3 HLS, and offers direct HLS casting with live/replay stream flag. Receiver compatibility/CORS and actual public endpoint availability need physical testing. Existing torrent/Cinema flow unchanged. Fixture tests cover broadcast URLs, metadata and stream host validation.

## v2.8 Background/resumable downloads
The manual torrent download screen submits one job to a separate dataSync foreground service with progress notification. Atomic journal records the original link/file, selected media, destination and pause state. Incomplete pieces use app files rather than cache; restart reconstructs the native session against existing files for hash rechecking. Completed media moves into Cinema; explicit Cancel removes incomplete data. Android force-stop and dataSync timeout stop work; reopen to resume. Existing streaming relay does not stop managed downloads. Build uses retry for transient dependency failures and an alternate Maven Central endpoint for Kotlin. Device interruption tests pending.

## v2.9 Downloader diagnostics and controlled transfer test
Download-only jobs use normal piece scheduling rather than streaming deadlines. The native session explicitly enables standard peer discovery and resumes; Android uses the libtorrent POSIX disk backend. Tracker replies/errors, listening failures, checking state, connected peers and native storage errors are surfaced instead of an unexplained zero. No additional tracker sources are bundled. A Linux JNI integration fixture seeds locally generated bytes, checks a pre-existing partial piece and verifies the finished file. External torrent availability and Android device networking are not established by that test.

### v2.9 build correction
The native transfer test previously failed at JNI initialization. Linux JNI now resolves in its own configuration, extracts the Linux shared object, and supplies libtorrent4j.jni.path before running tests; Android runtime dependencies remain unchanged. Full test failures and reports are retained in CI. The transfer test remains required for APK compilation.

### Native test architecture correction
Select only lib/x86_64/libtorrent4j.so from the upstream multi-architecture Linux artifact for the Ubuntu x86_64 runner. Keep Android JNI packaging unchanged and retain the required transfer test.

## v3.0 Council-style functional review
Five review roles (Android lifecycle, downloader, media/casting, UX, QA) audited the current source and verified v2.9 build. Corrections: LAN relay rebinds when the Wi-Fi address changes and Cast waits for actual readiness; HTTP byte-range seeking and CORS preflight supported and range parsing fixture-tested; expected file size persisted and checked before recovery considers a completed destination valid; download foreground service holds a bounded renewable wake lock while active and releases it on pause/completion; notification permission requested on first explicit download. Existing source bookmarks and simple paste/choose/download Cinema flow retained. Native transfer and partial recovery test remains required. Phone/TV hardware and external source availability remain unverified.

## Liquid Shield
Official WireGuard userspace engine, encrypted user-imported .conf, app-only routing, Android VPN consent, tunnel/handshake status and opt-in guarded downloads. No public server or account bundled. Routes/DNS remain as specified by provider; casting may require compatible local routing. Observed-disconnect stop is best effort, not a kill switch. Phone testing required.

## v3.1 Liquid Pastel
App-wide light theme, shared rounded controls and text styling, pastel gradient hero, home Shield feature, Cinema download action, redesigned five-tab bottom navigation, and recolored launcher art. Existing feature screens use shared components; external websites retain their own appearance. The VPN feature requires an imported profile, not a bundled free service.

## v3.2 Smart Connect
One-time installation of OpenVPN for Android is required because the OpenGate/embedded OpenVPN module is GPL and this project has no declared project-wide compatible license. Smart Connect uses the upstream Apache-2.0 remote API, HTTPS VPN Gate directory, bounded profile validation, advertised speed/latency ranking, Android permissions, and actual UUID-matched status callback. No manual profile import for Smart Connect. Provider speed, availability, P2P policy, device routing and real hardware connectivity are not verified. VPN Gate is not a no-logs service. Torrent protection remains the explicit trusted WireGuard option. No OpenGate GPL code was imported.

## v4.0 Liquid Torrents
Dedicated native search for video and audio, built-in Internet Archive public-domain/open-license metadata search enabled by default, optional user-configured authorized Torznab endpoints (qBittorrent-compatible protocol), parallel source queries, duplicate removal, sort by seeds/size/title, truthful unknown seed counts, source status, and one-tap entry into the existing persistent media download service and VPN prompt after confirming sharing rights. Archive metadata is checked for a published torrent before transfer, and archive-host redirects are handled by the bounded HTTPS archive loader. No desktop Qt binary, arbitrary Python search plugins, or GPL qBittorrent source embedded. Single active transfer retained; simultaneous transfer/queue and arbitrary file types are not implemented. Live provider and hardware testing remain necessary.

## v4.1 embedded Python search
Chaquopy 17.2 embeds Python 3.10 (Android 7.0/API 24 minimum); the search center now invokes a reviewed bundled Python plugin via an independently implemented qBittorrent Nova-style class/prettyPrinter contract. This is not the upstream GPL Nova3 source or the full desktop search engine. Only the bundled open-license Archive plugin is enabled by default; arbitrary downloaded Python scripts and unofficial third-party index plugins are not loaded. Optional Torznab remains separate. Python fixtures test real plugin invocation, parsing, filtering, and rejection of unapproved modules. Live provider and Android-device tests remain necessary.

## v4.2 multi-source search
Two independently written qBittorrent-format Python plugins ship enabled by default: Internet Archive (license metadata) and Public Domain Torrents (classic films, catalog rights claim must be verified). Parallel Java provider dispatch, source toggles, result resolution and mocked HTML/JSON tests. Public Domain Torrents title and detail URL patterns were inspected; direct torrent transfer from that source has not been live-verified. The upstream GPL qBittorrent engine and its full community plugin collection are not bundled; no arbitrary Python execution or unreviewed plugins. No external desktop/API setup required for bundled sources.
