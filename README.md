# Liquid Music v0.3 — pastel integrated preview
Modified Seeker Android client, pinned at df34827cfb4c871b716573f034c8cfc2ebaaafd3, with ProjectM v2.3.57 and a direct local decoded PCM playback path (MediaExtractor / MediaCodec / AudioTrack). Search and transfers open in the original client navigation, with a shared now-playing strip and music tab. Completed audio transfers route internally. Local visualization uses the audible PCM instead of Android session-capture permission; an optional microphone source is separate. No Spotify integration. Debug-signed preview; device playback and visual timing must be validated. Known dependency advisories and 16 KB native library warning remain open.
This is a modified version of Soulseek.NET.  It is not maintained by,
endorsed by, or affiliated with the Soulseek.NET project or its author(s).
Only access or share files you are authorized to use. Upstream license and source notices accompany builds. Client version identity requires review before network deployment.
Source: https://github.com/jackBonadies/SeekerAndroid/tree/df34827cfb4c871b716573f034c8cfc2ebaaafd3 and https://github.com/johnneerdael/ProjectM-Android/tree/v2.3.57.

## v0.4 Liquid Flow
Adds a vsync-paced, real-PCM spectrum visualizer with eased radial animation, adaptive 360–720px ProjectM render targets, 30/60fps pacing, reduced native trails and transitions, and automatic fallback for sustained low FPS. Local library is a searchable full screen with shared navigation; Seeker activities use the modern pastel theme. Cast TV opens Android's compatible system mirroring or Google Home. Roku Miracast is supported only by compatible phones; native Roku streaming and direct Cast SDK output are not implemented. Hardware tests remain required.

## v0.5 input and sync repair
Always-visible Music, Mic and Cast Visuals controls, including immersive player; Cast shortcut on Seeker mini player. Screen casting is Android/Google Home mirroring only, not native Chromecast media sessions or Pixel-to-Roku streaming. Microphone source is explicitly selected, isolated from music PCM, retries alternative capture sources/sample rates, resumes after permission/settings or foreground return, and reports recording errors. Music uses PCM16, a rolling 2048-sample FFT with logarithmic bands and microphone gain adaptation. Rendering timing uses AudioTrack timestamps where available with playback-head fallback; adjustable visual offset -100 to +300ms (advance bounded by queued audio). Added deterministic signal tests. Device and TV verification remains required.
## v0.6 LM Pastel
User-selected persistent SAF folder catalog with nested folders, artist/album/song organization, search, embedded artwork or cover/folder/front/album/artwork image fallback and local cache; tap tracks to play. Five built-in visual modes plus ProjectM. Cast control is on the visualizer. Audio gain curve and stereo downmix corrected, regression tests added. Launcher and localized labels updated. Reported MessagePack and System.Text.Json package updates attempted. Native television streaming is not yet verified. No hardware validation claimed.

## v0.6.1 receiver transport
Native Google Cast SDK sender and custom web receiver source are included; registration/hosting/app ID and actual device verification are mandatory. Local same-Wi-Fi visuals-only browser transport included. Roku companion channel remains outstanding. No screen-mirroring shortcut. Only normalized spectrum and style data are sent; phone keeps audio. MilkDrop presets remain local. See receiver/README.md.

## v0.7.8 — visualizer casting repair
Mirror phone screen uses Android Cast settings or Google Home for actual device screen mirroring (controls/notifications may also appear). The default Google Cast media receiver uses a buffered H.264 stream of actual on-phone visualizer frames, letterboxed without changing the phone composition. Liquid Flow shares its one rendered bitmap, and MilkDrop copies its actual SurfaceView buffer. The same-Wi-Fi browser receives actual JPEG frames, with no independent animation. Audio remains on the phone in visuals-only modes. Native system mirroring, HDMI/TV processing and wireless video can introduce latency; hardware TV checks remain outstanding.


## v0.7.9: send my music to the TV
Cast visuals > Send my music to the TV shares the songs in your LM Pastel library with LM Pastel TV over the existing token-scoped local address (songs.txt list and song/N files). Nothing is sent until you choose it, and Stop sending or Stop TV output ends it. The phone must stay on the same Wi-Fi with LM Pastel open. Physical TV validation pending.

## 0.8.0 catalog organization
The catalog includes only explicitly selected SAF folders (multiple sources supported); it never adds device-wide MediaStore audio or unselected queue items. Select the music transfer/download folder explicitly to include it. Back and Forward retain group, filter, query and list position; artists drill into albums. The organizer detects local filename/metadata discrepancies, can look up MusicBrainz candidates for up to 50 tracks, and provides a per-field per-song review before writing. Uniform filenames use disc-track title.extension; renumbering requires review. Supported embedded-tag fixtures: MP3, FLAC, M4A, Ogg, AIFF and WMA. Other formats can be renamed but embedded writes are skipped. The SAF provider must permit creation and rename; verified staged copies preserve the original as a hidden .LM-Pastel-backup sibling. No backup is indexed; never overwrite an existing song. jaudiotagger 3.0.1 is LGPL-2.1-or-later; binary and corresponding source are pinned and licensed in the support package. Physical provider behavior remains to be tested.


## 0.8.1 playback controls
Repeat now cycles through Off, Track and Queue. Track repeats the current song; Queue repeats the active playback collection, including an album or playlist opened from the catalog. Existing shuffle behavior and queue ordering are retained.
