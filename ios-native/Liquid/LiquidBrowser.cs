using CoreGraphics;
using Foundation;
using UIKit;
namespace AnimaSeek.iOS.Liquid;
internal sealed class LiquidBrowser : UIViewController
{
    private record State(int Mode,string? Artist,string? Album,string Search,nfloat Offset);
    private record Entry(string Title,string Detail,string? Key,LiquidTrack? Track);
    private readonly List<State> back=[],forward=[];
    private State state=new(0,null,null,"",0);
    private readonly UISearchBar search=new(){Placeholder="Search selected catalog"};
    private readonly UITableView table=new(CGRect.Empty,UITableViewStyle.Plain);
    private readonly UILabel caption=LiquidTheme.Label("",14,true);
    private UIButton previous=null!,next=null!;
    private List<LiquidTrack> tracks=[];
    private List<Entry> entries=[];private Rows? source;
    private List<LiquidTrack> scope=[];
    private readonly Action<LiquidTrack[],int> play;
    private readonly Action<LiquidTrack> edit;
    private readonly Action<LiquidTrack[]> organize;
    private bool restoring;
    internal LiquidBrowser(Action<LiquidTrack[],int> play,Action<LiquidTrack> edit,Action<LiquidTrack[]> organize){this.play=play;this.edit=edit;this.organize=organize;Title="Music catalog";}
    internal void Update(List<LiquidTrack> items){tracks=items;if(IsViewLoaded)Build(true);}
    public override void ViewDidLoad(){base.ViewDidLoad();View!.BackgroundColor=LiquidTheme.Paper;var root=new UIStackView{Axis=UILayoutConstraintAxis.Vertical,Spacing=7,TranslatesAutoresizingMaskIntoConstraints=false};View.AddSubview(root);NSLayoutConstraint.ActivateConstraints([root.TopAnchor.ConstraintEqualTo(View.SafeAreaLayoutGuide.TopAnchor),root.BottomAnchor.ConstraintEqualTo(View.SafeAreaLayoutGuide.BottomAnchor),root.LeadingAnchor.ConstraintEqualTo(View.LeadingAnchor,8),root.TrailingAnchor.ConstraintEqualTo(View.TrailingAnchor,-8)]);
        previous=LiquidTheme.Button("‹ Back",()=>Step(back,forward));next=LiquidTheme.Button("Forward ›",()=>Step(forward,back));root.AddArrangedSubview(Row(previous,next));root.AddArrangedSubview(Row(LiquidTheme.Button("Artists",()=>Go(new(0,null,null,"",0))),LiquidTheme.Button("Albums",()=>Go(new(1,null,null,"",0))),LiquidTheme.Button("Songs",()=>Go(new(2,null,null,"",0)))));root.AddArrangedSubview(search);root.AddArrangedSubview(caption);root.AddArrangedSubview(LiquidTheme.Button("Review / organize current view",()=>{if(scope.Count>0)organize(scope.ToArray());}));root.AddArrangedSubview(table);table.Source=source=new Rows(this);table.RowHeight=68;table.BackgroundColor=LiquidTheme.Paper;table.KeyboardDismissMode=UIScrollViewKeyboardDismissMode.OnDrag;search.TextChanged+=(_,e)=>{if(!restoring){state=state with {Search=e.SearchText,Offset=0};Build(false);}};search.SearchButtonClicked+=(_,_)=>search.ResignFirstResponder();Build(false);
    }
    private static UIStackView Row(params UIView[] views)=>new(views){Axis=UILayoutConstraintAxis.Horizontal,Distribution=UIStackViewDistribution.FillEqually,Spacing=6};
    private State Capture()=>state with {Search=search.Text??"",Offset=table.ContentOffset.Y};
    private void Go(State target){back.Add(Capture());if(back.Count>80)back.RemoveAt(0);forward.Clear();Restore(target);}
    private void Step(List<State> source,List<State> destination){if(source.Count==0)return;destination.Add(Capture());var target=source[^1];source.RemoveAt(source.Count-1);Restore(target);}
    private void Restore(State target){state=target;restoring=true;search.Text=target.Search;restoring=false;Build(false);table.LayoutIfNeeded();table.SetContentOffset(new CGPoint(0,Math.Max(0,target.Offset)),false);}
    private void Build(bool preserve){nfloat offset=preserve?table.ContentOffset.Y:0;string query=state.Search.Trim();scope=tracks.Where(t=>(state.Artist==null||LiquidOrganization.Key(string.IsNullOrWhiteSpace(t.Artist)?"Unknown artist":t.Artist)==state.Artist||LiquidOrganization.Key(t.AlbumArtist)==state.Artist)&&(state.Album==null||LiquidOrganization.AlbumKey(t)==state.Album)&&(query.Length==0||$"{t.Title} {t.Artist} {t.Album} {t.AlbumArtist} {t.Genre}".Contains(query,StringComparison.OrdinalIgnoreCase))).ToList();entries=[];
        if(state.Mode==0){foreach(var g in scope.GroupBy(t=>LiquidOrganization.Key(string.IsNullOrWhiteSpace(t.Artist)?"Unknown artist":t.Artist)).OrderBy(g=>g.Key)){var t=g.First();entries.Add(new(string.IsNullOrWhiteSpace(t.Artist)?"Unknown artist":t.Artist,$"{g.Select(LiquidOrganization.AlbumKey).Distinct().Count()} albums · {g.Count()} songs",g.Key,null));}}
        else if(state.Mode==1){foreach(var g in scope.GroupBy(LiquidOrganization.AlbumKey).OrderBy(g=>g.Key)){var t=g.First();entries.Add(new(string.IsNullOrWhiteSpace(t.Album)?"Unknown album":t.Album,$"{(t.AlbumArtist.Length>0?t.AlbumArtist:t.Artist)} · {g.Count()} songs",g.Key,null));}}
        else foreach(var t in scope.OrderBy(LiquidOrganization.AlbumKey).ThenBy(t=>t.Disc).ThenBy(t=>t.Number==0?uint.MaxValue:t.Number).ThenBy(t=>t.Title,StringComparer.OrdinalIgnoreCase))entries.Add(new((t.Number>0?$"{t.Number:00}  ":"")+t.Title,$"{t.Artist} · {t.Album}",null,t));
        caption.Text=$"{scope.Count} songs · "+(state.Mode==0?"Artists":state.Mode==1?"Albums":"Songs");previous.Enabled=back.Count>0;next.Enabled=forward.Count>0;table.ReloadData();table.LayoutIfNeeded();table.SetContentOffset(new CGPoint(0,Math.Max(0,offset)),false);
    }
    private void Select(int n){var entry=entries[n];if(entry.Track is { } t){var songs=entries.Where(e=>e.Track!=null).Select(e=>e.Track!).ToArray();play(songs,Array.IndexOf(songs,t));return;}if(state.Mode==0)Go(new(1,entry.Key,null,"",0));else Go(new(2,state.Artist,entry.Key,"",0));}
    private sealed class Rows(LiquidBrowser owner):UITableViewSource
    {
        public override nint RowsInSection(UITableView tableview,nint section)=>owner.entries.Count;
        public override UITableViewCell GetCell(UITableView tableView,NSIndexPath indexPath){var entry=owner.entries[indexPath.Row];var cell=tableView.DequeueReusableCell("music-row")??new UITableViewCell(UITableViewCellStyle.Subtitle,"music-row");cell.TextLabel!.Text=entry.Title;cell.DetailTextLabel!.Text=entry.Detail;cell.TextLabel.TextColor=LiquidTheme.Ink;cell.DetailTextLabel.TextColor=LiquidTheme.Ink;cell.BackgroundColor=UIColor.White;cell.Accessory=entry.Track==null?UITableViewCellAccessory.DisclosureIndicator:UITableViewCellAccessory.DetailButton;return cell;}
        public override void RowSelected(UITableView tableView,NSIndexPath indexPath){tableView.DeselectRow(indexPath,true);owner.Select(indexPath.Row);}
        public override void AccessoryButtonTapped(UITableView tableView,NSIndexPath indexPath){if(owner.entries[indexPath.Row].Track is { } t)owner.edit(t);}
    }
}
