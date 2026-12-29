using Android.App;
using Android.OS;
using Android.Content;
using Android.Widget;
using Android.Views;
namespace Seeker {
 [Activity(Label="Liquid Music", MainLauncher=true, Exported=true, Theme="@android:style/Theme.Material.NoActionBar")]
 public class LiquidHome : Activity {
  protected override void OnCreate(Bundle savedInstanceState) {
   base.OnCreate(savedInstanceState);
   var layout=new LinearLayout(this){Orientation=Orientation.Vertical};
   layout.SetPadding(32,64,32,32);
   var title=new TextView(this){Text="LIQUID MUSIC",TextSize=28};
   layout.AddView(title);
   var subtitle=new TextView(this){Text="Search and download music you are authorized to access, or play local audio."};
   layout.AddView(subtitle);
   var search=new Button(this){Text="Soulseek • Search and downloads"};
   search.Click+=(s,e)=>StartActivity(new Intent(this,typeof(MainActivity)));
   layout.AddView(search);
   var player=new Button(this){Text="Music library • ProjectM visualizer"};
   player.Click+=(s,e)=>{var i=new Intent(); i.SetClassName(PackageName,"com.liquidmusic.player.MainActivity"); StartActivity(i);};
   layout.AddView(player);
   SetContentView(layout);
  }
 }
}
