# Liquid Music v0.3 — pastel integrated preview
Modified Seeker Android client, pinned at df34827cfb4c871b716573f034c8cfc2ebaaafd3, with ProjectM v2.3.57 and a direct local decoded PCM playback path (MediaExtractor / MediaCodec / AudioTrack). Search and transfers open in the original client navigation, with a shared now-playing strip and music tab. Completed audio transfers route internally. Local visualization uses the audible PCM instead of Android session-capture permission; an optional microphone source is separate. No Spotify integration. Debug-signed preview; device playback and visual timing must be validated. Known dependency advisories and 16 KB native library warning remain open.
This is a modified version of Soulseek.NET.  It is not maintained by,
endorsed by, or affiliated with the Soulseek.NET project or its author(s).
Only access or share files you are authorized to use. Upstream license and source notices accompany builds. Client version identity requires review before network deployment.
Source: https://github.com/jackBonadies/SeekerAndroid/tree/df34827cfb4c871b716573f034c8cfc2ebaaafd3 and https://github.com/johnneerdael/ProjectM-Android/tree/v2.3.57.

## v0.4 Liquid Flow
Adds a vsync-paced, real-PCM spectrum visualizer with eased radial animation, adaptive 360–720px ProjectM render targets, 30/60fps pacing, reduced native trails and transitions, and automatic fallback for sustained low FPS. Local library is a searchable full screen with shared navigation; Seeker activities use the modern pastel theme. Cast TV opens Android's compatible system mirroring or Google Home. Roku Miracast is supported only by compatible phones; native Roku streaming and direct Cast SDK output are not implemented. Hardware tests remain required.
