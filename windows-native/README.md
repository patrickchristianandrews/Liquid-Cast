# LM Pastel — Windows 0.8.1
Release guide prepared December 21, 2026.

Native Windows x64 music player, using WPF, NAudio, TagLibSharp and the Soulseek.NET protocol library. Windows 10/11 x64; requires no separate .NET installation when using the self-contained distribution. The Windows edition is a new independent implementation with the existing pastel branding; Android and iPhone are untouched. Local selected-folder catalog, album/artist/genre filtering, history, queue, one-button repeat Off / Song / Queue (album or playlist), Hearted and user playlists, native PCM-reactive visualizer, embedded/sidecar lyrics, album details, selected metadata editing and direct Soulseek account/search/browse/download. Metadata remains a proposed review, and original backups go to %LOCALAPPDATA%\LM Pastel\Backups. Online metadata lookup is opt-in and limited per batch. File names are uniformly disc-track title. Source files are never added automatically and downloads aren't cataloged until their folder is selected. No native direct TV receiver or ProjectM preset engine is included in this Windows version; the full-screen visualizer can be displayed on a Windows external display or through Windows' own wireless display feature where supported. Live peer connectivity, actual audio hardware and television testing remain outstanding.

## Install
Extract the portable ZIP to a regular folder and double-click LM-Pastel.exe, or run the included Install-LM-Pastel.cmd to copy files into your user profile and create a Start menu shortcut. No administrator or separate runtime needed. Verify SHA-256 from the release; this is not Authenticode-signed. Do not bypass blocking security warnings. All files in the ZIP must stay together. In Catalog choose Folders, then Add folder.

## Build
`dotnet publish LM-Pastel.Windows.csproj -c Release -r win-x64 --self-contained true -o publish`
The Windows smoke checks invoke --self-test and --ui-smoke with a marker-file argument.

## License and source
This is an independent application using Soulseek.NET. This is a modified version of Soulseek.NET.  It is not maintained by,
endorsed by, or affiliated with the Soulseek.NET project or its author(s).
The protocol dependency is unmodified Soulseek.NET 10.0.2 (GPL-3.0 + additional terms), exact source: https://github.com/jpdillingham/Soulseek.NET/tree/94fba7d4056796af067e6d7b2a8628099723cd26 ; NAudio 2.2.1 MIT: https://github.com/naudio/NAudio/tree/v2.2.1 ; TagLibSharp 2.3.0 LGPL-2.1: https://github.com/mono/taglib-sharp/tree/2.3.0. The app is GPL-3.0 with applicable additional terms. Dependency DLLs are separate, not bundled into a single executable. Source and notices accompany the download. Client identifier 486281 is a new, project-specific identity; searched published ranges, no known conflict. If a conflict is reported the version identifier must be changed.
