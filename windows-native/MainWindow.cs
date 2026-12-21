// <copyright file="MainWindow.cs" company="LM Pastel">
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

using System.IO;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Media;
using System.Windows.Media.Imaging;
using System.Windows.Threading;
using Microsoft.Win32;
using System.Collections.ObjectModel;
using System.Text.Json;
using System.Net.Http;
using Soulseek;
using IOFile=System.IO.File;
using IODirectory=System.IO.Directory;

namespace LMPastel;
internal sealed class MainWindow:Window
{
 static readonly Brush Ink=new SolidColorBrush(Color.FromRgb(43,35,61)),Paper=new SolidColorBrush(Color.FromRgb(248,245,255)),Lilac=new SolidColorBrush(Color.FromRgb(229,220,249)),Mint=new SolidColorBrush(Color.FromRgb(210,239,232));
 readonly Settings settings=Catalog.Load();
 readonly Player player=new();
 List<Song> songs=[];
 readonly ObservableCollection<Song> queue=[];
 Song? current; int queueIndex=-1;
 readonly ListBox listing=new(){SelectionMode=SelectionMode.Extended};readonly ListBox queueList=new();
 readonly TextBox filter=new(){MinWidth=190}; readonly ComboBox genre=new(){MinWidth=140}; readonly ComboBox mode=new(){MinWidth=110}; 
 readonly TextBlock status=new(){TextWrapping=TextWrapping.Wrap};
 readonly TextBlock now=new(){FontSize=18,FontWeight=FontWeights.SemiBold,TextTrimming=TextTrimming.CharacterEllipsis};
 readonly TextBlock detail=new(){TextTrimming=TextTrimming.CharacterEllipsis};
 readonly Button back,forward,playButton,heartButton,repeatButton;
 readonly Slider seek=new(){Minimum=0,Maximum=1}; readonly Slider volume=new(){Minimum=0,Maximum=1,Value=.8,Width=100};
 readonly Visualizer visual; readonly Image art=new(){Width=72,Height=72,Stretch=Stretch.UniformToFill}; readonly TextBlock lyricOverlay=new(){TextWrapping=TextWrapping.Wrap,FontSize=16,TextAlignment=TextAlignment.Center,Foreground=Brushes.White,VerticalAlignment=VerticalAlignment.Bottom,Margin=new Thickness(18),Background=new SolidColorBrush(Color.FromArgb(150,36,26,58))};
 readonly CheckBox lyrics=new(){Content="Lyrics",Margin=new Thickness(8)};
 bool restoring,updatingSeek; string artistScope="",albumScope="",playlistScope="",viewMode="Artists"; 
 readonly Stack<Browse> previous=[],next=[];
 record Browse(string Mode,string Artist,string Album,string Playlist,string Query,string Genre,double Offset);
 record Entry(string Label,string? Group,Song? Song){public override string ToString()=>Label;}
 readonly TabControl tabs=new();
 readonly SoulseekClient slsk=new(486281,new SoulseekClientOptions(enableListener:true,listenPort:50023,acceptDistributedChildren:false,maximumConcurrentDownloads:2));
 readonly TextBox user=new(){MinWidth=180}, remoteQuery=new(){MinWidth=260};
 readonly PasswordBox password=new(){MinWidth=180};readonly ListBox remoteList=new(){SelectionMode=SelectionMode.Single}; readonly TextBlock networkStatus=new(){TextWrapping=TextWrapping.Wrap};
 readonly ObservableCollection<Remote> remote=[];
 readonly ObservableCollection<string> transfers=[];
 CancellationTokenSource? searchCancel,downloadCancel;
 record Remote(string User,string Filename,long Size,int Queue){public override string ToString()=>$"{Filename.Split('\\').Last()} · {User} · {Size/1048576.0:F1} MB · queue {Queue}";}
 public MainWindow()
 {
  Title="LM Pastel — Liquid Music";Width=1180;Height=790;MinWidth=840;MinHeight=620;Background=Paper;Foreground=Ink;FontFamily=new FontFamily("Segoe UI");FontSize=14;WindowStartupLocation=WindowStartupLocation.CenterScreen;
  var style=new Style(typeof(Button));style.Setters.Add(new Setter(Control.PaddingProperty,new Thickness(12,7,12,7)));style.Setters.Add(new Setter(FrameworkElement.MarginProperty,new Thickness(3)));style.Setters.Add(new Setter(Control.BackgroundProperty,Lilac));style.Setters.Add(new Setter(Control.ForegroundProperty,Ink));Resources.Add(typeof(Button),style);
  var root=new DockPanel{Margin=new Thickness(18)};Content=root;
  var header=new DockPanel{Margin=new Thickness(0,0,0,10)};
  var brand=new TextBlock{Text="◉  LM Pastel",FontSize=27,FontWeight=FontWeights.Bold,Foreground=Ink};header.Children.Add(brand);DockPanel.SetDock(header,Dock.Top);root.Children.Add(header);
  var footer=new StackPanel();DockPanel.SetDock(footer,Dock.Bottom);root.Children.Add(footer);
  var footerGrid=new Grid{Margin=new Thickness(0,8,0,0)};footerGrid.ColumnDefinitions.Add(new(){Width=new GridLength(85)});footerGrid.ColumnDefinitions.Add(new(){Width=new GridLength(1,GridUnitType.Star)});footerGrid.ColumnDefinitions.Add(new(){Width=GridLength.Auto});
  footerGrid.Children.Add(art);var trackInfo=new StackPanel();trackInfo.Children.Add(now);trackInfo.Children.Add(detail);Grid.SetColumn(trackInfo,1);footerGrid.Children.Add(trackInfo);
  var transport=new WrapPanel{VerticalAlignment=VerticalAlignment.Center};transport.Children.Add(B("⏮ Previous",()=>Move(-1)));playButton=B("▶ Play",()=>{if(current==null)PlaySelection();else player.Toggle();});transport.Children.Add(playButton);transport.Children.Add(B("Next ⏭",()=>Move(1)));heartButton=B("♡ Heart",Heart);transport.Children.Add(heartButton);repeatButton=B(RepeatLabel(),()=>{settings.RepeatMode=(settings.RepeatMode+1)%3;UpdateRepeat();});transport.Children.Add(repeatButton);transport.Children.Add(volume);Grid.SetColumn(transport,2);footerGrid.Children.Add(transport);footer.Children.Add(footerGrid);footer.Children.Add(seek);
  seek.PreviewMouseLeftButtonUp+=(s,e)=>{if(!updatingSeek)player.Seek(seek.Value);};volume.ValueChanged+=(s,e)=>player.Volume=(float)volume.Value;
  footer.Children.Add(status);
  var contentGrid=new Grid();contentGrid.ColumnDefinitions.Add(new(){Width=new GridLength(1.1,GridUnitType.Star)});contentGrid.ColumnDefinitions.Add(new(){Width=new GridLength(1,GridUnitType.Star)});root.Children.Add(contentGrid);
  visual=new Visualizer(player);var visualPanel=new DockPanel{Margin=new Thickness(0,0,14,0)};
  var visualBar=new WrapPanel();visualBar.Children.Add(B("Change visual",()=>visual.Next()));visualBar.Children.Add(lyrics);visualBar.Children.Add(B("Full visualizer",FullVisual));DockPanel.SetDock(visualBar,Dock.Bottom);visualPanel.Children.Add(visualBar);
  var stage=new Grid{ClipToBounds=true};stage.Children.Add(visual);stage.Children.Add(lyricOverlay);visualPanel.Children.Add(stage);contentGrid.Children.Add(visualPanel);
  Grid.SetColumn(tabs,1);contentGrid.Children.Add(tabs);
  var catalogPanel=new DockPanel{Margin=new Thickness(8)};tabs.Items.Add(new TabItem{Header="Catalog",Content=catalogPanel});
  var tools=new WrapPanel();back=B("‹ Back",GoBack);forward=B("Forward ›",GoForward);tools.Children.Add(back);tools.Children.Add(forward);tools.Children.Add(B("Folders",ManageFolders));tools.Children.Add(B("Refresh",()=>_ =Refresh()));
  DockPanel.SetDock(tools,Dock.Top);catalogPanel.Children.Add(tools);
  var filters=new WrapPanel{Margin=new Thickness(0,6,0,6)};foreach(var m in new[]{"Artists","Albums","Songs","Playlists"})mode.Items.Add(m);mode.SelectedIndex=0;filters.Children.Add(mode);filter.ToolTip="Filter catalog";filters.Children.Add(filter);filters.Children.Add(genre);DockPanel.SetDock(filters,Dock.Top);catalogPanel.Children.Add(filters);
  var actions=new WrapPanel();actions.Children.Add(B("Play",PlaySelection));actions.Children.Add(B("Add to queue",()=>{foreach(var t in SelectedSongs())queue.Add(t);status.Text="Added to queue.";}));actions.Children.Add(B("Heart 💜",()=>{foreach(var t in SelectedSongs())ToggleHeart(t,false);Save();Render();}));actions.Children.Add(B("Add to playlist",AddPlaylist));actions.Children.Add(B("Review metadata",Review));actions.Children.Add(B("Track information",TrackInfo));DockPanel.SetDock(actions,Dock.Bottom);catalogPanel.Children.Add(actions);
  VirtualizingStackPanel.SetIsVirtualizing(listing,true);VirtualizingStackPanel.SetVirtualizationMode(listing,VirtualizationMode.Recycling);ScrollViewer.SetCanContentScroll(listing,true);catalogPanel.Children.Add(listing);listing.MouseDoubleClick+=(s,e)=>ActivateEntry();
  mode.SelectionChanged+=(s,e)=>{if(!restoring){Push();viewMode=mode.SelectedItem?.ToString()??"Artists";artistScope=albumScope=playlistScope="";Render(0);}};genre.SelectionChanged+=(s,e)=>{if(!restoring)Render();};filter.TextChanged+=(s,e)=>{if(!restoring)Render();};
  var qp=new DockPanel{Margin=new Thickness(8)};var qbar=new WrapPanel();qbar.Children.Add(B("Play selected",()=>{if(queueList.SelectedIndex>=0){queueIndex=queueList.SelectedIndex;Play(queue[queueIndex]);}}));qbar.Children.Add(B("Remove",()=>{if(queueList.SelectedItem is Song t){queue.Remove(t);queueIndex=current==null?-1:queue.IndexOf(current);}}));qbar.Children.Add(B("Clear",()=>{queue.Clear();queueIndex=-1;}));DockPanel.SetDock(qbar,Dock.Top);qp.Children.Add(qbar);queueList.ItemsSource=queue;queueList.DisplayMemberPath="Display";queueList.MouseDoubleClick+=(s,e)=>{if(queueList.SelectedIndex>=0){queueIndex=queueList.SelectedIndex;Play(queue[queueIndex]);}};qp.Children.Add(queueList);tabs.Items.Add(new TabItem{Header="Queue",Content=qp});
  tabs.Items.Add(new TabItem{Header="Soulseek",Content=NetworkPanel()});
  tabs.Items.Add(new TabItem{Header="Transfers",Content=new ListBox{ItemsSource=transfers,Margin=new Thickness(8)}});
  player.Ended+=()=>Dispatcher.InvokeAsync(AdvanceOnEnd);
  var timer=new DispatcherTimer{Interval=TimeSpan.FromMilliseconds(33)};timer.Tick+=(s,e)=>{visual.InvalidateVisual();updatingSeek=true;seek.Value=player.Length.TotalSeconds>0?player.Position.TotalSeconds/player.Length.TotalSeconds:0;updatingSeek=false;playButton.Content=player.Playing?"Ⅱ Pause":"▶ Play";if(current!=null)detail.Text=$"{current.Artist} · {current.Album} · {player.Position:mm\\:ss} / {player.Length:mm\\:ss}";lyricOverlay.Text=lyrics.IsChecked==true?CurrentLyric(current,player.Position.TotalSeconds):"";lyricOverlay.Visibility=string.IsNullOrWhiteSpace(lyricOverlay.Text)?Visibility.Collapsed:Visibility.Visible;};timer.Start();
  Closed+=(s,e)=>{timer.Stop();searchCancel?.Cancel();downloadCancel?.Cancel();player.Dispose();slsk.Dispose();};
  Loaded+=async(s,e)=>await Refresh();
 }
 static Button B(string label,Action click){var b=new Button{Content=label};b.Click+=(s,e)=>{try{click();}catch(Exception ex){MessageBox.Show(ex.Message,"LM Pastel",MessageBoxButton.OK,MessageBoxImage.Warning);}};return b;}
 static TextBlock Label(string s)=>new(){Text=s,VerticalAlignment=VerticalAlignment.Center,Margin=new Thickness(4),TextWrapping=TextWrapping.Wrap};
 void Save()=>Catalog.Save(settings);
 async Task Refresh(){status.Text="Scanning selected folders…";var roots=settings.Folders.ToArray();songs=await Task.Run(()=>Catalog.Scan(roots));restoring=true;string old=genre.SelectedItem?.ToString()??"All genres";genre.ItemsSource=new[]{"All genres"}.Concat(songs.Select(x=>x.Genre).Where(x=>x.Length>0).Distinct(StringComparer.OrdinalIgnoreCase).OrderBy(x=>x)).ToList();genre.SelectedItem=((IEnumerable<string>)genre.ItemsSource).Contains(old)?old:"All genres";restoring=false;Render();}
 void ManageFolders(){var d=new Window{Owner=this,Title="Catalog folders",Width=610,Height=350,WindowStartupLocation=WindowStartupLocation.CenterOwner,Background=Paper};var p=new DockPanel{Margin=new Thickness(16)};d.Content=p;var top=Label("Only selected folders are scanned. Remove leaves the files untouched.");DockPanel.SetDock(top,Dock.Top);p.Children.Add(top);var list=new ListBox{ItemsSource=settings.Folders.ToList()};var bar=new WrapPanel();bar.Children.Add(B("Add folder",()=>{var f=new OpenFolderDialog{Title="Choose a music folder",Multiselect=true};if(f.ShowDialog(d)==true){foreach(var x in f.FolderNames)if(!settings.Folders.Contains(x,StringComparer.OrdinalIgnoreCase))settings.Folders.Add(x);list.ItemsSource=settings.Folders.ToList();Save();}}));bar.Children.Add(B("Remove selected",()=>{if(list.SelectedItem is string x){settings.Folders.Remove(x);list.ItemsSource=settings.Folders.ToList();Save();}}));bar.Children.Add(B("Done",d.Close));DockPanel.SetDock(bar,Dock.Bottom);p.Children.Add(bar);p.Children.Add(list);d.ShowDialog();_ =Refresh();}
 double Offset()=>FindScroll(listing)?.VerticalOffset??0;
 static ScrollViewer? FindScroll(DependencyObject d){if(d is ScrollViewer v)return v;for(int i=0;i<VisualTreeHelper.GetChildrenCount(d);i++){var r=FindScroll(VisualTreeHelper.GetChild(d,i));if(r!=null)return r;}return null;}
 Browse State()=>new(viewMode,artistScope,albumScope,playlistScope,filter.Text,genre.SelectedItem?.ToString()??"All genres",Offset());
 void Push(){previous.Push(State());next.Clear();}
 void Restore(Browse s){restoring=true;viewMode=s.Mode;mode.SelectedItem=s.Mode;artistScope=s.Artist;albumScope=s.Album;playlistScope=s.Playlist;filter.Text=s.Query;genre.SelectedItem=s.Genre;restoring=false;Render(s.Offset);}
 void GoBack(){if(previous.Count==0)return;next.Push(State());Restore(previous.Pop());}
 void GoForward(){if(next.Count==0)return;previous.Push(State());Restore(next.Pop());}
 IEnumerable<Song> Filtered(){string q=filter.Text.Trim();var items=songs.AsEnumerable();if(genre.SelectedItem is string g&&g!="All genres")items=items.Where(t=>Catalog.Key(t.Genre)==Catalog.Key(g));if(q.Length>0)items=items.Where(t=>($"{t.Title} {t.Artist} {t.Album} {t.Genre}").Contains(q,StringComparison.OrdinalIgnoreCase));if(artistScope.Length>0)items=items.Where(t=>Catalog.Key(t.GroupArtist)==artistScope);if(albumScope.Length>0)items=items.Where(t=>t.AlbumKey==albumScope);if(playlistScope.Length>0){var ids=settings.Playlists.GetValueOrDefault(playlistScope)??[];items=items.Where(t=>ids.Contains(t.Path,StringComparer.OrdinalIgnoreCase));}return items;}
 void Render(double? offset=null){var pos=offset??Offset();var filtered=Filtered().ToList();var rows=new List<Entry>();string m=mode.SelectedItem?.ToString()??"Artists";
  if(m=="Playlists"&&playlistScope=="")rows=settings.Playlists.Keys.OrderBy(x=>x).Select(x=>new Entry($"{x}  ·  {filtered.Count(t=>settings.Playlists[x].Contains(t.Path,StringComparer.OrdinalIgnoreCase))} songs",x,null)).ToList();
  else if(m=="Artists"&&artistScope=="")rows=filtered.GroupBy(t=>Catalog.Key(t.GroupArtist)).OrderBy(g=>g.Key).Select(g=>new Entry($"{g.First().GroupArtist}  ·  {g.Select(t=>t.AlbumKey).Distinct().Count()} albums",g.Key,null)).ToList();
  else if((m=="Albums"||m=="Artists")&&albumScope=="")rows=filtered.GroupBy(t=>t.AlbumKey).OrderBy(g=>g.First().GroupAlbum).Select(g=>new Entry($"{g.First().GroupAlbum}  ·  {g.First().GroupArtist}  ·  {g.Count()} tracks",g.Key,null)).ToList();
  else rows=filtered.OrderBy(t=>t.GroupArtist).ThenBy(t=>t.GroupAlbum).ThenBy(t=>t.Disc).ThenBy(t=>t.Track==0?uint.MaxValue:t.Track).ThenBy(t=>t.Title).Select(t=>new Entry($"{((settings.Playlists.GetValueOrDefault("Hearted 💜")??[]).Contains(t.Path,StringComparer.OrdinalIgnoreCase)?"♥  ":"")}{t.Track:00}  {t.Title} — {t.Artist}",null,t)).ToList();
  listing.ItemsSource=rows;back.IsEnabled=previous.Count>0;forward.IsEnabled=next.Count>0;status.Text=settings.Folders.Count==0?"Choose Folders to add music.":$"{songs.Count} songs in {settings.Folders.Count} selected folders · {rows.Count} shown";
  Dispatcher.BeginInvoke(DispatcherPriority.Loaded,new Action(()=>FindScroll(listing)?.ScrollToVerticalOffset(pos)));
 }
 void ActivateEntry(){if(listing.SelectedItem is not Entry e)return;if(e.Song!=null){PlaySelection();return;}if(e.Group==null)return;Push();var m=mode.SelectedItem?.ToString();if(m=="Playlists")playlistScope=e.Group;else if(m=="Artists"&&artistScope=="")artistScope=e.Group;else albumScope=e.Group;Render(0);}
 List<Song> SelectedSongs(){var result=new List<Song>();foreach(var e in listing.SelectedItems.OfType<Entry>()){if(e.Song!=null)result.Add(e.Song);else if(e.Group!=null){var m=mode.SelectedItem?.ToString();result.AddRange(Filtered().Where(t=>m=="Playlists"?(settings.Playlists.GetValueOrDefault(e.Group)??[]).Contains(t.Path,StringComparer.OrdinalIgnoreCase):m=="Artists"&&artistScope==""?Catalog.Key(t.GroupArtist)==e.Group:t.AlbumKey==e.Group));}}return result.DistinctBy(t=>t.Path,StringComparer.OrdinalIgnoreCase).ToList();}
 void PlaySelection(){var selected=SelectedSongs();if(selected.Count==0)return;queue.Clear();foreach(var t in selected)queue.Add(t);if(selected.Count==1){foreach(var t in Filtered())if(t.Path!=selected[0].Path)queue.Add(t);}queueIndex=0;Play(queue[0]);}
 void Play(Song t){try{player.Start(t.Path);player.Volume=(float)volume.Value;current=t;now.Text=t.Title;detail.Text=t.Artist+" · "+t.Album;art.Source=Artwork(t);heartButton.Content=(settings.Playlists.GetValueOrDefault("Hearted 💜")??[]).Contains(t.Path,StringComparer.OrdinalIgnoreCase)?"♥ Hearted":"♡ Heart";}catch(Exception ex){status.Text="Playback failed: "+ex.Message;}}
 string RepeatLabel()=>settings.RepeatMode switch{1=>"↻ Repeat song",2=>"↻ Repeat queue",_=>"↻ Repeat off"};
 void UpdateRepeat(){repeatButton.Content=RepeatLabel();Save();}
 void AdvanceOnEnd(){int n=PlaybackOrder.AfterEnd(settings.RepeatMode,queueIndex,queue.Count);if(n<0){player.Dispose();return;}queueIndex=n;Play(queue[n]);queueList.SelectedIndex=n;}
 void Move(int step,bool wrap=true){if(queue.Count==0)return;var n=queueIndex+step;if(n<0||n>=queue.Count){if(!wrap){player.Dispose();return;}n=(n+queue.Count)%queue.Count;}queueIndex=n;Play(queue[n]);queueList.SelectedIndex=n;}
 void ToggleHeart(Song t,bool toggle=true){if(!settings.Playlists.TryGetValue("Hearted 💜",out var ls)){ls=[];settings.Playlists["Hearted 💜"]=ls;}int n=ls.FindIndex(x=>StringComparer.OrdinalIgnoreCase.Equals(x,t.Path));if(n<0)ls.Add(t.Path);else if(toggle)ls.RemoveAt(n);}
 void Heart(){if(current==null)return;ToggleHeart(current);Save();heartButton.Content=settings.Playlists["Hearted 💜"].Contains(current.Path,StringComparer.OrdinalIgnoreCase)?"♥ Hearted":"♡ Heart";Render();}
 void AddPlaylist(){var selected=SelectedSongs();if(selected.Count==0)return;var dialog=new Window{Owner=this,Title="Add to playlist",Width=380,Height=210,WindowStartupLocation=WindowStartupLocation.CenterOwner};var p=new StackPanel{Margin=new Thickness(14)};dialog.Content=p;var box=new ComboBox{IsEditable=true,ItemsSource=settings.Playlists.Keys,Text="New playlist"};p.Children.Add(Label("Choose or type a playlist name"));p.Children.Add(box);p.Children.Add(B("Add songs",()=>{string k=box.Text.Trim();if(k.Length==0)return;if(!settings.Playlists.TryGetValue(k,out var l))settings.Playlists[k]=l=[];foreach(var t in selected)if(!l.Contains(t.Path,StringComparer.OrdinalIgnoreCase))l.Add(t.Path);Save();dialog.Close();Render();}));dialog.ShowDialog();}
 static BitmapSource? Artwork(Song t){try{using var f=TagLib.File.Create(t.Path);var data=f.Tag.Pictures.FirstOrDefault()?.Data.Data;if(data==null){var directory=Path.GetDirectoryName(t.Path)!;var found=new[]{"cover.jpg","folder.jpg","front.jpg","album.jpg","cover.png"}.Select(n=>Path.Combine(directory,n)).FirstOrDefault(IOFile.Exists);if(found!=null)data=IOFile.ReadAllBytes(found);}if(data==null)return null;var image=new BitmapImage();using var ms=new MemoryStream(data);image.BeginInit();image.CacheOption=BitmapCacheOption.OnLoad;image.StreamSource=ms;image.DecodePixelWidth=260;image.EndInit();image.Freeze();return image;}catch{return null;}}
 static string CurrentLyric(Song? s,double seconds){if(s==null)return "";try{var side=Path.ChangeExtension(s.Path,".lrc");var lines=IOFile.Exists(side)?IOFile.ReadAllLines(side):s.Lyrics.Split('\n');var cues=lines.Select(l=>(Line:l,Match:System.Text.RegularExpressions.Regex.Match(l,@"^\[(\d+):(\d+(?:\.\d+)?)\]"))).Where(x=>x.Match.Success).Select(x=>(Time:60*double.Parse(x.Match.Groups[1].Value,System.Globalization.CultureInfo.InvariantCulture)+double.Parse(x.Match.Groups[2].Value,System.Globalization.CultureInfo.InvariantCulture),Text:x.Line[x.Match.Length..].Trim())).OrderBy(x=>x.Time).ToArray();return cues.Length>0?cues.LastOrDefault(x=>x.Time<=seconds).Text??"":string.Join("\n",lines.Where(x=>!string.IsNullOrWhiteSpace(x)).Take(3));}catch{return "";}}
 void FullVisual(){var d=new Window{Owner=this,Title="LM Pastel — Visualizer",Background=Brushes.Black,WindowState=WindowState.Maximized};var v=new Visualizer(player);var grid=new Grid();grid.Children.Add(v);var text=new TextBlock{Foreground=Brushes.White,FontSize=23,TextAlignment=TextAlignment.Center,VerticalAlignment=VerticalAlignment.Bottom,Margin=new Thickness(24)};grid.Children.Add(text);d.Content=grid;var ticker=new DispatcherTimer{Interval=TimeSpan.FromMilliseconds(33)};ticker.Tick+=(s,e)=>{v.InvalidateVisual();text.Text=lyrics.IsChecked==true?CurrentLyric(current,player.Position.TotalSeconds):"";};d.KeyDown+=(s,e)=>{if(e.Key==Key.Escape)d.Close();else if(e.Key==Key.Space)player.Toggle();};d.Closed+=(s,e)=>ticker.Stop();ticker.Start();d.Show();}
 void TrackInfo(){var t=SelectedSongs().FirstOrDefault()??current;if(t==null)return;var w=new Window{Owner=this,Title=t.Title,Width=520,Height=540,WindowStartupLocation=WindowStartupLocation.CenterOwner};var p=new StackPanel{Margin=new Thickness(16)};w.Content=new ScrollViewer{Content=p};var a=Artwork(t);if(a!=null)p.Children.Add(new Image{Source=a,Height=220,Stretch=Stretch.Uniform});p.Children.Add(new TextBlock{Text=$"{t.Title}\n{t.Artist}\n{t.Album}\n{t.Genre} · {t.Year}\nDisc {t.Disc}, track {t.Track}\n{t.Path}",TextWrapping=TextWrapping.Wrap});p.Children.Add(Label("Album tracklist"));foreach(var song in songs.Where(s=>s.AlbumKey==t.AlbumKey).OrderBy(s=>s.Disc).ThenBy(s=>s.Track))p.Children.Add(Label($"{song.Disc:00}-{song.Track:00}  {song.Title}"));if(t.Lyrics.Length>0)p.Children.Add(Label(t.Lyrics));w.ShowDialog();}
 void Review(){if(current!=null){if(MessageBox.Show("Stop playback to safely review and modify song files?","Metadata review",MessageBoxButton.OKCancel)!=MessageBoxResult.OK)return;player.Dispose();current=null;now.Text="";detail.Text="";}var selected=SelectedSongs();if(selected.Count==0)selected=Filtered().ToList();if(selected.Count==0)return;var editor=new ReviewWindow(this,selected);if(editor.ShowDialog()==true){if(player.Playing)player.Dispose();foreach(var p in editor.Results){foreach(var list in settings.Playlists.Values)for(int i=0;i<list.Count;i++)if(list[i]==p.Old)list[i]=p.New;for(int i=0;i<queue.Count;i++)if(queue[i].Path==p.Old)queue[i]=Catalog.Read(p.New);if(current?.Path==p.Old){current=null;now.Text="";detail.Text="";}}Save();_ =Refresh();}}
 FrameworkElement NetworkPanel(){var p=new DockPanel{Margin=new Thickness(8)};var top=new StackPanel();var login=new WrapPanel();login.Children.Add(Label("Username"));login.Children.Add(user);login.Children.Add(Label("Password"));login.Children.Add(password);login.Children.Add(B("Connect",()=>_ =Connect()));login.Children.Add(B("Disconnect",()=>{slsk.Disconnect();networkStatus.Text="Disconnected";}));top.Children.Add(login);var sbar=new WrapPanel();sbar.Children.Add(remoteQuery);sbar.Children.Add(B("Search",()=>_ =Search()));sbar.Children.Add(B("Cancel search",()=>searchCancel?.Cancel()));sbar.Children.Add(B("Browse user",()=>_ =BrowsePeer()));top.Children.Add(sbar);top.Children.Add(Label("Independent application using Soulseek.NET; not maintained, endorsed or affiliated with its authors. Direct peer connection. Only download or share music you are authorized to use. Passwords are not stored."));top.Children.Add(networkStatus);DockPanel.SetDock(top,Dock.Top);p.Children.Add(top);
  var bottom=new WrapPanel();bottom.Children.Add(B("Download selected",()=>_ =Download()));bottom.Children.Add(B("Cancel download",()=>downloadCancel?.Cancel()));DockPanel.SetDock(bottom,Dock.Bottom);p.Children.Add(bottom);remoteList.ItemsSource=remote;p.Children.Add(remoteList);return p;}
 async Task Connect(){try{networkStatus.Text="Connecting…";await slsk.ConnectAsync(user.Text.Trim(),password.Password);password.Clear();networkStatus.Text="Connected to Soulseek.";}catch(Exception e){networkStatus.Text="Login failed: "+e.Message;}}
 async Task Search(){if(string.IsNullOrWhiteSpace(remoteQuery.Text))return;searchCancel?.Cancel();searchCancel=new();var token=searchCancel.Token;remote.Clear();networkStatus.Text="Searching…";try{var result=await slsk.SearchAsync(new SearchQuery(remoteQuery.Text),options:new SearchOptions(searchTimeout:12000,responseLimit:150,fileLimit:3500),cancellationToken:token);if(token.IsCancellationRequested)return;foreach(var response in result.Responses)foreach(var f in response.Files.Where(x=>Catalog.IsAudio(x.Filename)))remote.Add(new(response.Username,f.Filename,f.Size,response.QueueLength));networkStatus.Text=$"{remote.Count} audio results";}catch(Exception e){networkStatus.Text="Search: "+e.Message;}}
 async Task BrowsePeer(){if(remoteList.SelectedItem is not Remote r)return;try{networkStatus.Text="Browsing "+r.User;var b=await slsk.BrowseAsync(r.User);remote.Clear();foreach(var folder in b.Directories)foreach(var f in folder.Files.Where(f=>Catalog.IsAudio(f.Filename)))remote.Add(new(r.User,f.Filename.Contains('\\')?f.Filename:folder.Name+"\\"+f.Filename,f.Size,0));networkStatus.Text=$"{remote.Count} files from {r.User}";}catch(Exception e){networkStatus.Text=e.Message;}}
 async Task Download(){if(remoteList.SelectedItem is not Remote r)return;if(downloadCancel!=null){networkStatus.Text="A download is already active.";return;}if(MessageBox.Show($"Download {r.Filename.Split('\\').Last()} from {r.User}? Only continue if you are authorized to obtain this file.","Confirm download",MessageBoxButton.OKCancel)!=MessageBoxResult.OK)return;
  var dialog=new OpenFolderDialog{Title="Choose download destination"};if(dialog.ShowDialog(this)!=true)return;string stem=Catalog.SafeTitle(Path.GetFileNameWithoutExtension(r.Filename.Split('\\').Last()));string ext=Path.GetExtension(r.Filename);string destination=Path.Combine(dialog.FolderName,stem+ext);if(IOFile.Exists(destination)){networkStatus.Text="File already exists.";return;}string temp=Path.Combine(dialog.FolderName,".LM-Pastel-"+Guid.NewGuid().ToString("N")+ext);downloadCancel=new();transfers.Add("Queued: "+r.Filename);int i=transfers.Count-1;try{await slsk.DownloadAsync(r.User,r.Filename,temp,r.Size,cancellationToken:downloadCancel.Token);if(new FileInfo(temp).Length!=r.Size)throw new IOException("Incomplete transfer");IOFile.Move(temp,destination,false);transfers[i]="Completed: "+destination;networkStatus.Text="Download complete. Add the destination to Catalog folders if needed.";_ =Refresh();}catch(Exception e){transfers[i]="Failed: "+e.Message;networkStatus.Text=e.Message;}finally{downloadCancel.Dispose();downloadCancel=null;try{if(IOFile.Exists(temp))IOFile.Delete(temp);}catch{}}}
}

internal sealed class Visualizer(Player player):FrameworkElement
{
 int style=0;readonly float[] smooth=new float[48];double phase;
 public void Next(){style=(style+1)%3;InvalidateVisual();}
 protected override void OnRender(DrawingContext dc){base.OnRender(dc);double w=ActualWidth,h=ActualHeight;if(w<1||h<1)return;var center=new Point(w/2,h/2);
  dc.DrawRectangle(new RadialGradientBrush(Color.FromRgb(54,37,87),Color.FromRgb(16,12,31)),null,new Rect(0,0,w,h));
  var bands=player.Bands();for(int i=0;i<bands.Length;i++)smooth[i]=Math.Max(bands[i],smooth[i]*.87f);phase+=.015;double max=Math.Min(w,h)*.42;
  for(int i=0;i<48;i++){double v=smooth[i];var c=Color.FromRgb((byte)(180+60*Math.Sin(i*.2+phase)),(byte)(170+65*Math.Sin(i*.2+phase+2)),(byte)(190+60*Math.Sin(i*.2+phase+4)));var brush=new SolidColorBrush(c);
   if(style==1){double bw=w/52;double bh=(.03+v*.82)*h;dc.DrawRoundedRectangle(brush,null,new Rect((i+2)*bw,h/2-bh/2,bw*.7,bh),bw*.35,bw*.35);}
   else if(style==2){double a=i*Math.PI*2/48+phase;double r=max*(.15+v*.8);dc.DrawEllipse(new SolidColorBrush(Color.FromArgb(150,c.R,c.G,c.B)),null,new Point(center.X+Math.Cos(a)*r,center.Y+Math.Sin(a)*r),5+35*v,5+35*v);}
   else{double a=i*Math.PI*2/48+phase;double r=max*.38;double rr=r+max*(.1+v*.5);dc.DrawLine(new Pen(brush,3+v*4),new Point(center.X+Math.Cos(a)*r,center.Y+Math.Sin(a)*r),new Point(center.X+Math.Cos(a)*rr,center.Y+Math.Sin(a)*rr));}
  }
  dc.DrawEllipse(new SolidColorBrush(Color.FromArgb(40,215,193,255)),null,center,max*.28,max*.28);
 }
}
