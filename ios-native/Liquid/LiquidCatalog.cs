// LM Pastel additions — GPL-3.0-or-later; see upstream LICENSE.
using System.Text;
using System.Text.RegularExpressions;
using Foundation;
using UIKit;

namespace AnimaSeek.iOS.Liquid;

internal sealed record LiquidTrack(string Path, string Title, string Artist, string Album, string Genre, uint Year, uint Number, string Lyrics, double Seconds)
{
    public string Display => string.IsNullOrWhiteSpace(Artist) ? Title : $"{Title} — {Artist}";
}

internal static class LiquidCatalog
{
    internal static readonly HashSet<string> Extensions = new(StringComparer.OrdinalIgnoreCase) { ".mp3", ".m4a", ".aac", ".wav", ".flac", ".aif", ".aiff", ".caf", ".mp4", ".alac" };
    internal static bool IsAudio(string path) => Extensions.Contains(System.IO.Path.GetExtension(path));
    private static string First(string[]? values) => values?.FirstOrDefault(v => !string.IsNullOrWhiteSpace(v)) ?? "";
    internal static LiquidTrack Read(string path)
    {
        string title = System.IO.Path.GetFileNameWithoutExtension(path);
        try
        {
            using var file = TagLib.File.Create(path);
            var tag = file.Tag;
            string lyrics = tag.Lyrics ?? "";
            var sidecar = System.IO.Path.ChangeExtension(path, ".lrc");
            if (string.IsNullOrEmpty(lyrics) && File.Exists(sidecar) && new FileInfo(sidecar).Length <= 512 * 1024) lyrics = File.ReadAllText(sidecar);
            return new(path, string.IsNullOrWhiteSpace(tag.Title) ? title : tag.Title, First(tag.Performers), tag.Album ?? "", First(tag.Genres), tag.Year, tag.Track, lyrics, file.Properties.Duration.TotalSeconds);
        }
        catch { return new(path, title, "", "", "", 0, 0, "", 0); }
    }
    internal static List<LiquidTrack> Scan(string root) => Directory.EnumerateFiles(root, "*", new EnumerationOptions { RecurseSubdirectories = true, IgnoreInaccessible = true, AttributesToSkip = FileAttributes.ReparsePoint }).Where(IsAudio).Select(Read).OrderBy(t => t.Artist, StringComparer.OrdinalIgnoreCase).ThenBy(t => t.Album, StringComparer.OrdinalIgnoreCase).ThenBy(t => t.Number).ThenBy(t => t.Title, StringComparer.OrdinalIgnoreCase).ToList();
    internal static UIImage? Artwork(LiquidTrack track)
    {
        try { using var file = TagLib.File.Create(track.Path); var data = file.Tag.Pictures?.FirstOrDefault()?.Data?.Data; if (data is { Length: > 0 and <= 8_000_000 }) { using var ns = NSData.FromArray(data); return UIImage.LoadFromData(ns); } } catch { }
        try { string root = System.IO.Path.GetDirectoryName(track.Path)!; foreach (string name in new[] { "cover.jpg", "folder.jpg", "front.jpg", "cover.png", "folder.png" }) { string p = System.IO.Path.Combine(root, name); if (File.Exists(p) && new FileInfo(p).Length <= 8_000_000) return UIImage.FromFile(p); } } catch { }
        return null;
    }
    internal static int Import(string source, string documents)
    {
        bool directory = Directory.Exists(source); if (!directory && !File.Exists(source)) return 0;
        string folder = System.IO.Path.Combine(documents, "Imported", Guid.NewGuid().ToString("N")); Directory.CreateDirectory(folder);
        var paths = directory ? Directory.EnumerateFiles(source, "*", new EnumerationOptions { RecurseSubdirectories = true, IgnoreInaccessible = true, AttributesToSkip = FileAttributes.ReparsePoint }) : new[] { source };
        int count = 0;
        foreach (string file in paths)
        {
            bool audio = IsAudio(file); string ext = System.IO.Path.GetExtension(file).ToLowerInvariant();
            if (!audio && (!directory || ext is not (".lrc" or ".jpg" or ".jpeg" or ".png"))) continue;
            string rel = directory ? System.IO.Path.GetRelativePath(source, file) : System.IO.Path.GetFileName(file);
            string dest = System.IO.Path.GetFullPath(System.IO.Path.Combine(folder, rel));
            if (!dest.StartsWith(folder + System.IO.Path.DirectorySeparatorChar, StringComparison.Ordinal)) continue;
            Directory.CreateDirectory(System.IO.Path.GetDirectoryName(dest)!);
            File.Copy(file, dest, overwrite: false); if (audio) count++;
        }
        if (count == 0) Directory.Delete(folder, true);
        return count;
    }
    internal static (string Title, string Artist) SuggestFromName(string path)
    {
        string stem = System.IO.Path.GetFileNameWithoutExtension(path);
        stem = Regex.Replace(stem, @"^\s*\d{1,3}\s*[-._)]\s*", "").Replace('_',' ').Trim();
        string[] split = stem.Split(" - ", 2, StringSplitOptions.TrimEntries);
        return split.Length == 2 ? (split[1],split[0]) : (stem, "");
    }
}

internal sealed class LiquidLists
{
    internal const string Hearted = "Hearted 💜";
    private readonly string file; private readonly string root;
    private readonly Dictionary<string, HashSet<string>> lists = new(StringComparer.OrdinalIgnoreCase) { [Hearted] = new(StringComparer.Ordinal) };
    internal LiquidLists(string documents, string support)
    {
        root = documents; file = System.IO.Path.Combine(support, "liquid-playlists.tsv");
        try { foreach(string line in File.ReadLines(file)) { var fields = line.Split('\t'); if(fields.Length!=2) continue; string name=Decode(fields[0]), path=Decode(fields[1]); if (!lists.TryGetValue(name,out var set)) lists[name]=set=new(StringComparer.Ordinal); if(path.Length>0)set.Add(path); } } catch { }
    }
    private static string Encode(string s) => Convert.ToBase64String(Encoding.UTF8.GetBytes(s));
    private static string Decode(string s) => Encoding.UTF8.GetString(Convert.FromBase64String(s));
    private string Key(string path) => System.IO.Path.GetRelativePath(root,path);
    internal string[] Names => lists.Keys.OrderBy(n=>n==Hearted?0:1).ThenBy(n=>n,StringComparer.OrdinalIgnoreCase).ToArray();
    internal bool Contains(string name,string path) => lists.TryGetValue(name,out var set)&&set.Contains(Key(path));
    internal void Create(string name) { name=name.Trim(); if(name.Length is 0 or > 80) throw new ArgumentException("Use a playlist name between 1 and 80 characters."); if(!lists.ContainsKey(name)) {lists[name]=new(StringComparer.Ordinal); Save();} }
    internal void Toggle(string name,string path){Create(name);var set=lists[name.Trim()]; string key=Key(path); if(!set.Add(key))set.Remove(key);Save();}
    private void Save(){string tmp=file+".tmp";File.WriteAllLines(tmp, lists.SelectMany(kv=>kv.Value.Count==0?new[]{Encode(kv.Key)+"\t"}:kv.Value.Select(v=>Encode(kv.Key)+"\t"+Encode(v)))); File.Move(tmp,file,true);}
}
