// <copyright file="ReviewWindow.cs" company="LM Pastel">
//     Copyright (c) 2026 LM Pastel.
//
//     This program is free software: you can redistribute it and/or modify
//     it under the terms of the GNU General Public License as published by
//     the Free Software Foundation, version 3.
//
//     This program is distributed in the hope that it will be useful,
//     but WITHOUT ANY WARRANTY; without even the implied warranty of
//     MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
//     GNU General Public License for more details.
//
//     You should have received a copy of the GNU General Public License
//     along with this program. If not, see https://www.gnu.org/licenses/.
//
//     This program is distributed with Additional Terms pursuant to Section 7
//     of the GPLv3. See the LICENSE file in the root directory of this
//     project for the complete terms and conditions.
//
//     SPDX-FileCopyrightText: 2026 LM Pastel
//     SPDX-License-Identifier: GPL-3.0-only
// </copyright>

using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using System.Net.Http;
using System.Text.Json;
using System.IO;
namespace LMPastel;
internal sealed class ReviewWindow:Window
{
 readonly List<Song> songs;readonly List<Proposal> proposals=[];readonly StackPanel body=new(){Margin=new Thickness(12)};
 readonly TextBlock note=new(){TextWrapping=TextWrapping.Wrap};readonly CheckBox renumber=new(){Content="Propose sequential track numbering by album and disc"};readonly CheckBox rename=new(){Content="Rename selected songs uniformly"};readonly Button apply;
 readonly Dictionary<string,uint> assigned=new(StringComparer.OrdinalIgnoreCase);
 public List<(string Old,string New)> Results{get;}=[];
 sealed class Proposal(Song song){public Song Song=song; public CheckBox Include=new(){IsChecked=false};public Dictionary<string,(CheckBox Check,TextBox Value)> Fields=[];}
 public ReviewWindow(MainWindow owner,List<Song> selected){Owner=owner;Title="Review metadata — nothing changes until confirmed";Width=800;Height=690;WindowStartupLocation=WindowStartupLocation.CenterOwner;songs=selected;
  var root=new DockPanel();Content=root;var top=new StackPanel{Margin=new Thickness(12)};top.Children.Add(new TextBlock{Text="Suggested tags and names",FontSize=22,FontWeight=FontWeights.Bold});top.Children.Add(note);top.Children.Add(renumber);top.Children.Add(rename);var bar=new WrapPanel();var all=new Button{Content="Select all songs"};all.Click+=(s,e)=>{foreach(var p in proposals)p.Include.IsChecked=true;};bar.Children.Add(all);var none=new Button{Content="Clear selection"};none.Click+=(s,e)=>{foreach(var p in proposals)p.Include.IsChecked=false;};bar.Children.Add(none);var online=new Button{Content="Look up selected online (max 20)"};online.Click+=async(s,e)=>{online.IsEnabled=false;try{await Lookup();}finally{online.IsEnabled=true;}};bar.Children.Add(online);top.Children.Add(bar);DockPanel.SetDock(top,Dock.Top);root.Children.Add(top);
  var footer=new WrapPanel{Margin=new Thickness(12)};apply=new Button{Content="Review and apply selected changes",Padding=new Thickness(10)};apply.Click+=(s,e)=>Commit();footer.Children.Add(apply);var cancel=new Button{Content="Cancel",Padding=new Thickness(10)};cancel.Click+=(s,e)=>Close();footer.Children.Add(cancel);DockPanel.SetDock(footer,Dock.Bottom);root.Children.Add(footer);
  root.Children.Add(new ScrollViewer{Content=body,VerticalScrollBarVisibility=ScrollBarVisibility.Auto});
  foreach(var group in songs.GroupBy(s=>s.AlbumKey+"|"+s.Disc)) {uint n=1;foreach(var song in group.OrderBy(s=>s.Track==0?uint.MaxValue:s.Track).ThenBy(s=>s.Path))assigned[song.Path]=n++;}
  foreach(var t in songs)Build(t);renumber.Checked+=(s,e)=>Renumber();renumber.Unchecked+=(s,e)=>{foreach(var p in proposals)p.Fields["Track"].Check.IsChecked=false;};note.Text=$"{songs.Count} songs. Check each song and each approved field; edit suggestions before applying. Originals are backed up when tags are written.";
 }
 void Build(Song t){var p=new Proposal(t);proposals.Add(p);var section=new StackPanel{Margin=new Thickness(3,6,3,14)};var top=new DockPanel();p.Include.Content=t.Display;top.Children.Add(p.Include);section.Children.Add(top);var suggestion=Catalog.Suggest(t);
  var vals=new Dictionary<string,(string Old,string New)>{{"Title",(t.Title,Catalog.Key(t.Title)==Catalog.Key(Path.GetFileNameWithoutExtension(t.Path))?suggestion.Title:t.Title)},{"Artist",(t.Artist,t.Artist.Length==0?suggestion.Artist:t.Artist)},{"Album",(t.Album,t.Album)},{"Album artist",(t.AlbumArtist,t.AlbumArtist.Length==0?t.Artist:t.AlbumArtist)},{"Genre",(t.Genre,t.Genre)},{"Disc",(t.Disc.ToString(),t.Disc.ToString())},{"Track",(t.Track.ToString(),t.Track==0?assigned[t.Path].ToString():t.Track.ToString())},{"Year",(t.Year.ToString(),t.Year.ToString())}};
  foreach(var (k,v) in vals){var row=new DockPanel{Margin=new Thickness(10,2,0,2)};var check=new CheckBox{Content=k,Width=125,IsChecked=v.Old!=v.New,VerticalAlignment=VerticalAlignment.Center};var before=new TextBlock{Text=v.Old,Width=180,TextTrimming=TextTrimming.CharacterEllipsis,VerticalAlignment=VerticalAlignment.Center};var val=new TextBox{Text=v.New,MinWidth=170};row.Children.Add(check);row.Children.Add(before);row.Children.Add(val);section.Children.Add(row);p.Fields[k]=(check,val);}body.Children.Add(new Border{BorderBrush=Brushes.LightGray,BorderThickness=new Thickness(0,0,0,1),Child=section});
 }
 void Renumber(){foreach(var p in proposals){p.Fields["Track"].Value.Text=assigned[p.Song.Path].ToString();p.Fields["Track"].Check.IsChecked=true;}}
 async Task Lookup(){using var http=new HttpClient{Timeout=TimeSpan.FromSeconds(12)};http.DefaultRequestHeaders.UserAgent.ParseAdd("LM-Pastel/0.8.1 (music metadata review)");int n=0;
 foreach(var p in proposals.Where(p=>p.Include.IsChecked==true).Take(20)){try{var title=p.Fields["Title"].Value.Text;var artist=p.Fields["Artist"].Value.Text;if(title.Length==0||artist.Length==0)continue;var uri="https://musicbrainz.org/ws/2/recording/?fmt=json&limit=5&query="+Uri.EscapeDataString("recording:\""+title+"\" AND artist:\""+artist+"\"");
  using var doc=JsonDocument.Parse(await http.GetStringAsync(uri));foreach(var hit in doc.RootElement.GetProperty("recordings").EnumerateArray()){if(!hit.TryGetProperty("title",out var name)||Catalog.Key(name.GetString())!=Catalog.Key(title))continue;var artists=hit.GetProperty("artist-credit").EnumerateArray().Select(a=>a.GetProperty("name").GetString()).ToArray();if(Catalog.Key(string.Join(" ",artists))!=Catalog.Key(artist))continue;if(hit.TryGetProperty("releases",out var releases)&&releases.GetArrayLength()==1){var album=releases[0].GetProperty("title").GetString()??"";if(album.Length>0&&album!=p.Song.Album){p.Fields["Album"].Value.Text=album;p.Fields["Album"].Check.IsChecked=true;}}break;}n++;note.Text=$"Looked up {n} tracks. Only unambiguous matching releases are suggested.";await Task.Delay(1100);
 }catch(Exception e){note.Text="Lookup skipped: "+e.Message;await Task.Delay(1200);}}
 }
 void Commit(){var selected=proposals.Where(p=>p.Include.IsChecked==true).ToList();if(selected.Count==0){note.Text="Select songs first.";return;}if(MessageBox.Show(this,$"Apply approved fields to {selected.Count} songs? {(rename.IsChecked==true?"Uniform names will also be applied.":"Names remain unchanged.")} Original tag backups are retained; collisions are skipped. Stop playback first.","Confirm file changes",MessageBoxButton.OKCancel)!=MessageBoxResult.OK)return;int fail=0;var errors=new List<string>();foreach(var p in selected){try{var fields=p.Fields.Where(f=>f.Value.Check.IsChecked==true).ToDictionary(f=>f.Key,f=>f.Value.Value.Text.Trim());var target=Catalog.Apply(p.Song,fields,rename.IsChecked==true);Results.Add((p.Song.Path,target));}catch(Exception e){fail++;errors.Add(p.Song.Title+": "+e.Message);}}MessageBox.Show(this,$"{Results.Count} completed, {fail} skipped. "+string.Join("\n",errors.Take(5)),"Metadata review");DialogResult=true;}
}
