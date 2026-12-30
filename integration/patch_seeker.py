from pathlib import Path
import re, shutil, sys
from xml.etree import ElementTree as ET
src=Path(sys.argv[1]); root=Path(sys.argv[2]); proj=src/'Seeker'
def change(path,fn):
    s=path.read_text(encoding='utf-8-sig')
    t=fn(s)
    assert t!=s, f'No changes applied: {path}'
    path.write_text(t,encoding='utf-8')
def replace(s,old,new):
    assert old in s, old
    return s.replace(old,new,1)
java=proj/'LiquidPlayer'/'MainActivity.java'
java.parent.mkdir(exist_ok=True)
shutil.copyfile(root/'app/src/main/java/com/liquidmusic/player/MainActivity.java',java)
shutil.copyfile(root/'app/src/main/java/com/liquidmusic/player/LiquidSignal.java',proj/'LiquidPlayer'/'LiquidSignal.java')
shutil.copyfile(root/'app/src/main/java/com/liquidmusic/player/MusicService.java',proj/'LiquidPlayer'/'MusicService.java')
shutil.copyfile(root/'app/src/main/java/com/liquidmusic/player/MusicCatalog.java',proj/'LiquidPlayer'/'MusicCatalog.java')
shutil.copyfile(root/'app/src/main/java/com/liquidmusic/player/CatalogOrganizer.java',proj/'LiquidPlayer'/'CatalogOrganizer.java')
shutil.copyfile(root/'app/libs/jaudiotagger.jar',proj/'LiquidPlayer'/'jaudiotagger.jar')
shutil.copyfile(root/'integration/JAUDIOTAGGER-LICENSE.txt',proj/'LiquidPlayer'/'JAUDIOTAGGER-LICENSE.txt')
shutil.copyfile(root/'app/src/main/java/com/liquidmusic/player/TvOutput.java',proj/'LiquidPlayer'/'TvOutput.java')
shutil.copyfile(root/'app/src/main/java/com/liquidmusic/player/MusicShare.java',proj/'LiquidPlayer'/'MusicShare.java')
shutil.copyfile(root/'app/src/main/java/com/liquidmusic/player/VisualTs.java',proj/'LiquidPlayer'/'VisualTs.java')
shutil.copyfile(root/'app/src/main/java/com/liquidmusic/player/VisualHls.java',proj/'LiquidPlayer'/'VisualHls.java')
shutil.copyfile(root/'app/src/main/java/com/liquidmusic/player/PastelCastOptions.java',proj/'LiquidPlayer'/'PastelCastOptions.java')
shutil.copyfile(root/'receiver/index.html',proj/'LiquidPlayer'/'lm_receiver.html')
shutil.copyfile(root/'app/libs/projectM-TV-core.aar',proj/'LiquidPlayer'/'projectM.aar')
for extra in ['Look', 'Sheets', 'SongLyrics', 'LyricsText', 'LiquidEq', 'SleepClock', 'Scene']:
    shutil.copyfile(root/f'app/src/main/java/com/liquidmusic/player/{extra}.java',proj/'LiquidPlayer'/f'{extra}.java')
change(proj/'Seeker.csproj',lambda s:replace(s,'</Project>','''  <ItemGroup>
    <AndroidJavaSource Include="LiquidPlayer/Look.java" />
    <AndroidJavaSource Include="LiquidPlayer/Sheets.java" />
    <AndroidJavaSource Include="LiquidPlayer/SongLyrics.java" />
    <AndroidJavaSource Include="LiquidPlayer/LyricsText.java" />
    <AndroidJavaSource Include="LiquidPlayer/LiquidEq.java" />
    <AndroidJavaSource Include="LiquidPlayer/SleepClock.java" />
    <AndroidJavaSource Include="LiquidPlayer/Scene.java" />
    <AndroidLibrary Include="LiquidPlayer/projectM.aar" Bind="false" />
    <AndroidJavaSource Include="LiquidPlayer/MainActivity.java" />
    <AndroidJavaSource Include="LiquidPlayer/LiquidSignal.java" />
    <AndroidJavaSource Include="LiquidPlayer/MusicService.java" />
    <AndroidJavaSource Include="LiquidPlayer/MusicCatalog.java" />
    <AndroidJavaSource Include="LiquidPlayer/CatalogOrganizer.java" />
    <AndroidLibrary Remove="LiquidPlayer/jaudiotagger.jar" />
    <AndroidLibrary Include="LiquidPlayer/jaudiotagger.jar" Bind="false" />
    <AndroidAsset Include="LiquidPlayer/JAUDIOTAGGER-LICENSE.txt" LogicalName="JAUDIOTAGGER-LICENSE.txt" />
    <AndroidJavaSource Include="LiquidPlayer/TvOutput.java" />
    <AndroidJavaSource Include="LiquidPlayer/MusicShare.java" />
    <AndroidJavaSource Include="LiquidPlayer/VisualTs.java" />
    <AndroidJavaSource Include="LiquidPlayer/VisualHls.java" />
    <AndroidJavaSource Include="LiquidPlayer/PastelCastOptions.java" />
    <AndroidAsset Include="LiquidPlayer/lm_receiver.html" LogicalName="lm_receiver.html" />
    <PackageReference Include="Xamarin.GooglePlayServices.Cast.Framework" Version="121.5.0.2" />
  </ItemGroup>
</Project>'''))
manifest=proj/'Properties'/'AndroidManifest.xml'
def modify_manifest(s):
    s=s.replace('package="com.companyname.andriodapp1"','package="com.liquidmusic.player"').replace('android:versionCode="152"','android:versionCode="192"').replace('android:versionName="3.15.1"','android:versionName="0.9.2"').replace('android:label="@string/app_name"','android:label="LM Pastel"').replace('android:icon="@mipmap/ic_launcher"','android:icon="@drawable/liquid_icon"')
    s=replace(s,'</application>','<meta-data android:name="com.google.android.gms.cast.framework.OPTIONS_PROVIDER_CLASS_NAME" android:value="com.liquidmusic.player.PastelCastOptions" />\n<activity android:name="com.liquidmusic.player.MainActivity" android:exported="false" android:launchMode="singleTop" android:theme="@style/DefaultLight_Modern" android:configChanges="orientation|screenSize|smallestScreenSize|screenLayout|keyboardHidden" />\n<service android:name="com.liquidmusic.player.MusicService" android:exported="false" android:foregroundServiceType="mediaPlayback" />\n</application>')
    if 'android.permission.READ_MEDIA_AUDIO' not in s: s=replace(s,'</manifest>','<uses-permission android:name="android.permission.READ_MEDIA_AUDIO" />\n</manifest>')
    if 'android.permission.READ_EXTERNAL_STORAGE' not in s: s=replace(s,'</manifest>','<uses-permission android:name="android.permission.READ_EXTERNAL_STORAGE" android:maxSdkVersion="32" />\n</manifest>')
    s=replace(s,'</manifest>','<uses-permission android:name="android.permission.RECORD_AUDIO" />\n<uses-permission android:name="android.permission.MODIFY_AUDIO_SETTINGS" />\n<uses-permission android:name="android.permission.FOREGROUND_SERVICE" />\n<uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK" />\n<uses-feature android:glEsVersion="0x00030000" android:required="true" />\n</manifest>')
    return replace(s,'<application','<queries><package android:name="com.google.android.apps.chromecast.app" /></queries>\n<application')
change(manifest,modify_manifest)
shutil.copyfile(root/'integration/liquid_icon.xml',proj/'Resources'/'drawable'/'liquid_icon.xml')
shutil.copyfile(root/'integration/liquid_mini.xml',proj/'Resources'/'drawable'/'liquid_mini.xml')
(proj/'Resources'/'drawable-night').mkdir(exist_ok=True)
shutil.copyfile(root/'integration/liquid_mini_night.xml',proj/'Resources'/'drawable-night'/'liquid_mini.xml')
# Start directly in Seeker's existing home/search/transfers/browse navigation.
main=proj/'Main'/'MainActivity.cs'
def modify_main(s):
    s=replace(s,' * Copyright 2021 Seeker',' * Copyright 2021 Seeker\n * Copyright 2026 Liquid Music contributors\n * Modified: integrated music navigation and persistent now-playing strip.')
    s=replace(s,'navigation.SetOnNavigationItemSelectedListener(this);','''navigation.SetOnNavigationItemSelectedListener(this);
            FindViewById(Resource.Id.liquid_mini).Click += (sender, args) => OpenLiquidPlayer(true);
            FindViewById(Resource.Id.liquid_mini_cast).Click += (sender, args) => { var i = new Intent(); i.SetClassName(PackageName, "com.liquidmusic.player.MainActivity"); i.PutExtra("cast_visuals", true); i.PutExtra("from_soulseek", true); i.AddFlags(ActivityFlags.ReorderToFront | ActivityFlags.SingleTop); StartActivity(i); };
            FindViewById(Resource.Id.liquid_mini_play).Click += (sender, args) =>
            {
                var pref = GetSharedPreferences("liquid_music", Android.Content.FileCreationMode.Private);
                string waiting = pref.GetString("track", ""); if (waiting == "" || waiting == "Choose music") { OpenLiquidPlayer(true); return; }
                var command = new Intent();
                command.SetClassName(PackageName, "com.liquidmusic.player.MusicService");
                command.SetAction("toggle");
                try { ContextCompat.StartForegroundService(this, command); } catch (Exception e) { Logger.Debug("music toggle " + e.Message); }
                new Handler(Looper.MainLooper).PostDelayed(UpdateLiquidMini, 250);
            };''')
    s=replace(s,'public bool OnNavigationItemSelected(IMenuItem item)\n        {','''private void OpenLiquidPlayer(bool fromSoulseek = false)
        {
            var i = new Intent();
            i.SetClassName(PackageName, "com.liquidmusic.player.MainActivity");
            i.PutExtra("from_soulseek", fromSoulseek);
            i.AddFlags(ActivityFlags.ReorderToFront | ActivityFlags.SingleTop);
            StartActivity(i);
        }

        private void UpdateLiquidMini()
        {
            if (IsDestroyed) return;
            var pref = GetSharedPreferences("liquid_music", Android.Content.FileCreationMode.Private);
            if (pager?.CurrentItem == 2 && pref.GetBoolean("soul_new", false)) pref.Edit().PutBoolean("soul_new", false).Apply();
            var label = FindViewById<TextView>(Resource.Id.liquid_mini_title);
            var under = FindViewById<TextView>(Resource.Id.liquid_mini_sub);
            var play = FindViewById<ImageButton>(Resource.Id.liquid_mini_play);
            bool on = pref.GetBoolean("playing", false);
            string track = pref.GetString("track", ""), artist = pref.GetString("artist", "");
            bool none = track == "" || track == "Choose music";
            if (label != null) label.Text = none ? "Your music" : track;
            if (under != null) under.Text = none ? "Tap to open the player" : on ? (artist == "" ? "Playing" : artist) : (artist == "" ? "Paused" : artist + " · Paused");
            string artFor = pref.GetString("art_for", "");
            if (artFor != liquidArt)
            {
                liquidArt = artFor;
                var cover = artFor == "" ? null : Android.Graphics.BitmapFactory.DecodeFile(System.IO.Path.Combine(FilesDir.AbsolutePath, "now.jpg"));
                if (cover != null) FindViewById<ImageView>(Resource.Id.liquid_mini_art)?.SetImageBitmap(cover);
            }
            if (play != null) { play.SetImageResource(on ? Resource.Drawable.liquid_pause : Resource.Drawable.liquid_play); play.ContentDescription = on ? "Pause" : "Play"; }
        }

        protected override void OnResume()
        {
            base.OnResume();
            LiquidTick();
            var pref = GetSharedPreferences("liquid_music", Android.Content.FileCreationMode.Private);
            FollowLiquidDarkMode(pref);
            var destination = pref.GetString("nav", "");
            if (destination == "discover" || destination == "search" || destination == "downloads" || destination == "home" || destination == "browse")
            {
                pref.Edit().Remove("nav").Apply();
                if (destination == "discover")
                {
                    // back to where they were; the first time to Search, or to the sign in
                    if (!PreferencesState.CurrentlyLoggedIn) destination = "home";
                    else if (pager == null || pager.CurrentItem != 0) { liquidFirst = false; return; }
                    else destination = "search";
                }
                pager?.SetCurrentItem(destination == "search" ? 1 : destination == "downloads" ? 2 : destination == "browse" ? 3 : 0, false);
            }
            else if (liquidFirst)
            {
                // The music player is the app's home screen. It opens over this one once, when the app is started from
                // its icon. After that this screen stays where it is, so folder pickers, settings, notifications and
                // a locked phone never throw anybody out of a search.
                OpenLiquidPlayer();
            }
            liquidFirst = false;
        }

        private void FollowLiquidDarkMode(ISharedPreferences pref)
        {
            // follow the Dark Mode switch of the player, once for every change
            if (pref.Contains("dark"))
            {
                int mode = pref.GetBoolean("dark", false) ? 2 : 1;
                if (pref.GetInt("dark_synced", 0) != mode)
                {
                    pref.Edit().PutInt("dark_synced", mode).Apply();
                    if (PreferencesState.DayNightMode != mode)
                    {
                        PreferencesState.DayNightMode = mode;
                        PreferencesManager.SaveDayNightMode();
                        AndroidX.AppCompat.App.AppCompatDelegate.DefaultNightMode = mode;
                    }
                }
            }
        }

        private string liquidArt = "";
        private bool liquidFirst;
        private readonly Handler liquidTicker = new Handler(Looper.MainLooper);

        protected override void OnPause()
        {
            liquidTicker.RemoveCallbacksAndMessages(null);
            base.OnPause();
        }

        private void LiquidTick()
        {
            liquidTicker.RemoveCallbacksAndMessages(null);
            UpdateLiquidMini();
            liquidTicker.PostDelayed(LiquidTick, 1000);
        }

        public bool OnNavigationItemSelected(IMenuItem item)
        {''')
    s=replace(s,'backPressedCallback = new GenericOnBackPressedCallback(false, onBackPressedAction);','''// added first, so it only runs when nothing here has something to go back to
            OnBackPressedDispatcher.AddCallback(new GenericOnBackPressedCallback(true, (cb) => { if (IsTaskRoot) OpenLiquidPlayer(); else Finish(); }));   // a second copy above a chat or settings closes, as Seeker expects
            liquidFirst = !reborn && Intent?.Action == Intent.ActionMain && Intent.HasCategory(Intent.CategoryLauncher)
                && Intent.GetIntExtra(DownloadForegroundService.FromTransferString, -1) != 2 && Intent.GetIntExtra(WishlistController.FromWishlistString, -1) != 1;
            backPressedCallback = new GenericOnBackPressedCallback(false, onBackPressedAction);''')
    s=replace(s,'case Resource.Id.navigation_home:\n                    pager.SetCurrentItem(0, false);','''case Resource.Id.navigation_liquid_music:
                    OpenLiquidPlayer(true);
                    return false;
                case Resource.Id.navigation_home:
                    pager.SetCurrentItem(0, false);''')
    # Upstream debug key hooks intercept volume buttons; remove them from this debug-signed preview.
    start=s.index('        #if DEBUG\n        public override bool DispatchKeyEvent')
    end=s.index('            return base.DispatchKeyEvent(e);',start)
    s=s[:start]+s[start:end].split('            if (e.KeyCode')[0]+s[end:]
    return s
change(main,modify_main)
tr=proj/'Transfers'/'TransfersFragment.cs'
def modify_transfers(s):
    needle='this.StartActivity(playFileIntent);'
    return replace(s,needle,'''if ((playFileIntent.Type != null && playFileIntent.Type.StartsWith("audio/", System.StringComparison.OrdinalIgnoreCase))
                    || System.Text.RegularExpressions.Regex.IsMatch(tiPlay.FullFilename ?? "", @"\\.(mp3|flac|wav|m4a|aac|ogg|opus|aiff|wma)$", System.Text.RegularExpressions.RegexOptions.IgnoreCase))
                    { playFileIntent.SetClassName(this.Context.PackageName, "com.liquidmusic.player.MainActivity"); playFileIntent.PutExtra("from_soulseek", true); playFileIntent.AddFlags(ActivityFlags.ReorderToFront | ActivityFlags.SingleTop); }
                this.StartActivity(playFileIntent);''')
change(tr,modify_transfers)
layout=proj/'Resources'/'layout'/'activity_main.xml'
def modify_layout(s):
    s=replace(s,'android:layout_above="@id/navigation"','android:layout_above="@id/liquid_mini"')
    return replace(s,'        <com.google.android.material.bottomnavigation.BottomNavigationView','''        <LinearLayout
            android:id="@+id/liquid_mini"
            android:layout_width="match_parent"
            android:layout_height="64dp"
            android:layout_above="@+id/navigation"
            android:layout_marginHorizontal="10dp"
            android:layout_marginVertical="5dp"
            android:paddingHorizontal="12dp"
            android:orientation="horizontal"
            android:gravity="center_vertical"
            android:background="@drawable/liquid_mini"
            android:clickable="true"
            android:focusable="true">
            <ImageView android:layout_width="40dp" android:layout_height="40dp"
                android:id="@+id/liquid_mini_art" android:scaleType="centerCrop" android:src="@drawable/liquid_icon" android:contentDescription="Open the player"/>
            <LinearLayout android:layout_width="0dp" android:layout_height="wrap_content"
                android:layout_weight="1" android:orientation="vertical" android:paddingStart="10dp">
                <TextView android:id="@+id/liquid_mini_title" android:layout_width="match_parent"
                    android:layout_height="wrap_content" android:ellipsize="end" android:maxLines="1"
                    android:text="Your music library" android:textColor="?attr/normalTextColor" android:textStyle="bold" android:textSize="15sp"/>
                <TextView android:id="@+id/liquid_mini_sub" android:layout_width="match_parent" android:layout_height="wrap_content"
                    android:ellipsize="end" android:maxLines="1" android:text="" android:alpha="0.75" android:textColor="?attr/normalTextColor" android:textSize="12sp"/>
            </LinearLayout>
            <ImageButton android:id="@+id/liquid_mini_cast" android:layout_width="48dp" android:layout_height="48dp"
                android:background="?android:attr/selectableItemBackgroundBorderless" android:src="@drawable/liquid_cast"
                android:tint="?attr/normalTextColor" android:contentDescription="Show the visuals on a TV"/>
            <ImageButton android:id="@+id/liquid_mini_play" android:layout_width="48dp" android:layout_height="48dp"
                android:background="?android:attr/selectableItemBackgroundBorderless" android:src="@drawable/liquid_play"
                android:tint="?attr/normalTextColor" android:contentDescription="Play"/>
        </LinearLayout>
        <com.google.android.material.bottomnavigation.BottomNavigationView''')
change(layout,modify_layout)
change(proj/'Resources'/'menu'/'navigation_menu.xml',lambda s:replace(s,'<menu xmlns:android="http://schemas.android.com/apk/res/android">','''<menu xmlns:android="http://schemas.android.com/apk/res/android">
    <item android:id="@+id/navigation_liquid_music"
        android:icon="@drawable/liquid_note" android:title="Player"/>'''))
change(main,lambda s:s.replace('navigator.Menu.GetItem(position)','navigator.Menu.GetItem(position + 1)'))
for icon in ('play','pause','cast','note'): shutil.copyfile(root/f'integration/liquid_{icon}.xml',proj/'Resources'/'drawable'/f'liquid_{icon}.xml')
change(proj/'Resources'/'values'/'strings.xml',lambda s:replace(s,'<string name="home_tab">Home</string>','<string name="home_tab">Account</string>'))
# The same colors as the player, light and dark.
def colors(s):
    for a,b in (('#4f58c4','#6c35ea'),('#F3EDF7','#fbf6ff'),('#FEF7FF','#f6eeff'),('#1d1c2a','#100c28'),('#535DEE','#7c3aed'),('#595BFF','#9a5bff'),('#ff120f08','#ff0c0920'),('#120f08','#0c0920'),('#DEE0FF','#e3d5ff'),('#2E3478','#5a2be0'),('#3b417f','#33245f'),('#c9ceff','#d9b0ff'),('#ff202020','#ff19133a'),('#ff282828','#ff19133a')): s=s.replace(a,b)
    return s
change(proj/'Resources'/'values'/'themes.xml',colors)
def login(s): return colors(s).replace('<item name="colorSurfaceLogin">#202020','<item name="colorSurfaceLogin">#19133a')
for f in ('values','values-night'): change(proj/'Resources'/f/'styles.xml',login)
# Developer warnings flash the screen red and stop the app on slow reads; a person should never see them.
change(proj/'SeekerApplication.cs',lambda s:s.replace('.PenaltyFlashScreen()','').replace('.PenaltyDeathOnNetwork()',''))
import re
for lang,word in {'ca':'Compte','ar':'الحساب','da':'Konto','cs':'Účet','es':'Cuenta','de':'Konto','hu':'Fiók','fr':'Compte','it':'Account','in':'Akun','no':'Konto','ja':'アカウント','pt-rBR':'Conta','pt-rPT':'Conta','nl':'Account','ru':'Аккаунт','pl':'Konto','uk':'Акаунт','zh-rCN':'账号','sr':'Налог','vi':'Tài khoản'}.items():
    change(proj/'Resources'/('values-'+lang)/'strings.xml',lambda s:re.sub(r'(<string name="home_tab">)[^<]*',lambda m:m.group(1)+word,s))
change(proj/'Resources'/'values'/'colors.xml',lambda s:s.replace('#ff120f08','#ff0c0920'))
# Notifications bring the open Soulseek screen forward instead of stacking another one.
for f in ('Main/DownloadForegroundService.cs','Main/UploadForegroundService.cs','Main/SeekerKeepAliveService.cs','Services/UploadService.cs'):
    change(proj/f,lambda s:s.replace('AddFlags(ActivityFlags.SingleTop);','AddFlags(ActivityFlags.SingleTop | ActivityFlags.ReorderToFront);'))
# When Android brings back only the player, Soulseek still signs in, shares and finishes its downloads.
change(proj/'Login'/'LoginFragment.cs',lambda s:replace(s,'private void ReconnectIfNeeded()','public static void ReconnectIfNeeded()'))
change(proj/'Helpers'/'ForegroundLifecycleTracker.cs',lambda s:replace(s,'                HasAppEverStarted = true;\n','''                HasAppEverStarted = true;
                if (activity is not MainActivity)
                {
                    try { LoginFragment.ReconnectIfNeeded(); }
                    catch (Exception e) { Logger.Debug("sign in from the player failed: " + e.Message); }
                }
'''))
# The player shows whether Soulseek is connected and a dot when a download has finished.
change(proj/'SeekerApplication.cs',lambda s:replace(s,'            SeekerState.SoulseekClient.StateChanged += SoulseekClient_StateChanged;','''            SeekerState.SoulseekClient.StateChanged += SoulseekClient_StateChanged;
            var liquid = GetSharedPreferences("liquid_music", FileCreationMode.Private);
            liquid.Edit().PutBoolean("playing", false).PutBoolean("soul_on", false).PutBoolean("soul_new", false).Apply();
            SeekerState.SoulseekClient.StateChanged += (lmFrom, lmState) => liquid.Edit().PutBoolean("soul_on", lmState.State.HasFlag(SoulseekClientStates.LoggedIn)).Apply();
            SeekerState.SoulseekClient.TransferStateChanged += (lmFrom, lmDone) => { if (lmDone.Transfer.Direction == TransferDirection.Download && lmDone.Transfer.State.HasFlag(TransferStates.Succeeded)) liquid.Edit().PutBoolean("soul_new", true).Apply(); };'''))
for f in ('Services/UploadService.cs','Services/FileSystemService.cs'):
    change(proj/f,lambda s:s.replace('SeekerState.MainActivityRef.ContentResolver','Android.App.Application.Context.ContentResolver'))
change(proj/'Seeker.csproj',lambda s:replace(s,'<SupportedOSPlatformVersion>23<','<SupportedOSPlatformVersion>24<'))
# Keep Seeker's original theme selection and matching Material widget resources.
# The integrated music player's own pastel layout and mini-player are unchanged.
change(proj/'Resources'/'values'/'strings.xml',lambda s:replace(s,'<string name="app_name">Seeker</string>','<string name="app_name">LM Pastel</string>'))
# The generated launcher activity and localized resources can override the app manifest label.
for resource in (proj/'Resources').glob('values*/strings.xml'):
    raw=resource.read_text(encoding='utf-8-sig')
    updated=re.sub(r'(<string\s+name="app_name"[^>]*>)[\s\S]*?(</string>)',r'\g<1>LM Pastel\g<2>',raw)
    if raw!=updated: resource.write_text(updated,encoding='utf-8')
change(main,lambda s:replace(s,'[Activity(Label = "@string/app_name",','[Activity(Label = "LM Pastel", Icon = "@drawable/liquid_icon",'))
# Patch reported package advisories while retaining the same MessagePack release line.
for project in [proj/'Seeker.csproj',src/'Common'/'Common.csproj']:
    raw=project.read_text(encoding='utf-8-sig')
    raw=raw.replace('10.0.3','10.0.16').replace('2.5.198','2.5.307')
    project.write_text(raw,encoding='utf-8')


# Explicitly match the chosen Seeker light/dark theme for entered credentials.
for layout_path in [proj/'Resources'/'layout'/'login_viewflipper.xml',proj/'Resources'/'layout'/'edit_text_password_dialog_content.xml']:
    raw=layout_path.read_text(encoding='utf-8-sig')
    def readable(m):
        t=m.group(0)
        for attr,val in [('android:textColor','?attr/normalTextColor'),('android:textColorHint','?attr/mainTextColorHinted')]:
            pattern=r'\b'+re.escape(attr)+r'="[^"]*"'
            if re.search(pattern,t): t=re.sub(pattern,attr+'="'+val+'"',t)
            else: t=t[:-2]+' '+attr+'="'+val+'"/>' if t.endswith('/>') else t[:-1]+' '+attr+'="'+val+'">'
        return t
    updated=re.sub(r'<(?:EditText|androidx\.appcompat\.widget\.AppCompatEditText|com\.google\.android\.material\.textfield\.TextInputEditText)\b[^>]*>',readable,raw,flags=re.S)
    ET.fromstring(updated)
    layout_path.write_text(updated,encoding='utf-8')
# A note about Wi-Fi was only for testing, and the app speaks of itself by its own name.
change(proj/'Helpers'/'ConnectionReceiver.cs',lambda s:re.sub(r'SeekerApplication\.Toaster\.ShowToast\("Is Connected[^;]*;','{ }',s))
own=('keep_alive_service_subtitle','seeker_needs_dl_dir_content','force_filesystem_subtitle','seeker_running','seeker_running_content','successfully_exported','error_dialog_content')
for f in (proj/'Resources').glob('values*/strings.xml'):
    s=f.read_text(encoding='utf-8-sig');t=re.sub(r'(<string name="(?:'+'|'.join(own)+r')">)(.*?)(</string>)',lambda m:m.group(1)+m.group(2).replace('SeekerAndroid','LM Pastel').replace('Seeker','LM Pastel')+m.group(3),s,flags=re.S)
    if t!=s: f.write_text(t,encoding='utf-8')
# Closing the app closes it: no "is running" notice unless the person turns that on, and it goes when the app is swiped away.
# Downloads and music each keep the app awake by themselves while they are going.
change(proj/'Helpers'/'PreferencesManager.cs',lambda s:replace(s,'prefs.GetBoolean(KeyConsts.M_ServiceOnStartup, true)','prefs.GetBoolean("LM_KeepRunning", false)').replace('KeyConsts.M_ServiceOnStartup','"LM_KeepRunning"'))
change(proj/'Settings'/'SettingsActivity.Host.cs',lambda s:replace(s,'PreferencesState.StartServiceOnStartup = true;','PreferencesState.StartServiceOnStartup = false;'))
change(proj/'Main'/'SeekerKeepAliveService.cs',lambda s:replace(s,'        public override void OnCreate()','        public override void OnTaskRemoved(Intent rootIntent)\n        {\n            StopSelf();\n            base.OnTaskRemoved(rootIntent);\n        }\n\n        public override void OnCreate()'))
