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
shutil.copyfile(root/'app/src/main/java/com/liquidmusic/player/TvReceiverActivity.java',proj/'LiquidPlayer'/'TvReceiverActivity.java')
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
change(proj/'Seeker.csproj',lambda s:replace(s,'</Project>','''  <ItemGroup>
    <AndroidLibrary Include="LiquidPlayer/projectM.aar" Bind="false" />
    <AndroidJavaSource Include="LiquidPlayer/MainActivity.java" />
    <AndroidJavaSource Include="LiquidPlayer/TvReceiverActivity.java" />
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
    s=s.replace('package="com.companyname.andriodapp1"','package="com.liquidmusic.player.tv"').replace('android:versionCode="152"','android:versionCode="181"').replace('android:versionName="3.15.1"','android:versionName="0.8.0-tv"').replace('android:label="@string/app_name"','android:label="LM Pastel TV"').replace('android:icon="@mipmap/ic_launcher"','android:icon="@drawable/liquid_icon"')
    s=replace(s,'</application>','<meta-data android:name="com.google.android.gms.cast.framework.OPTIONS_PROVIDER_CLASS_NAME" android:value="com.liquidmusic.player.PastelCastOptions" />\n<activity android:name="com.liquidmusic.player.MainActivity" android:exported="false" android:launchMode="singleTop" android:theme="@style/DefaultLight_Modern" android:configChanges="orientation|screenSize|keyboardHidden" />\n<service android:name="com.liquidmusic.player.MusicService" android:exported="false" android:foregroundServiceType="mediaPlayback" />\n</application>')
    if 'android.permission.READ_MEDIA_AUDIO' not in s: s=replace(s,'</manifest>','<uses-permission android:name="android.permission.READ_MEDIA_AUDIO" />\n</manifest>')
    if 'android.permission.READ_EXTERNAL_STORAGE' not in s: s=replace(s,'</manifest>','<uses-permission android:name="android.permission.READ_EXTERNAL_STORAGE" android:maxSdkVersion="32" />\n</manifest>')
    s=replace(s,'</manifest>','<uses-permission android:name="android.permission.RECORD_AUDIO" />\n<uses-permission android:name="android.permission.MODIFY_AUDIO_SETTINGS" />\n<uses-permission android:name="android.permission.FOREGROUND_SERVICE" />\n<uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK" />\n<uses-feature android:glEsVersion="0x00030000" android:required="true" />\n</manifest>')
    s=s.replace('<application ', '<application android:banner="@drawable/lm_tv_banner" android:usesCleartextTraffic="true" ')
    s=s.replace('</application>','<activity android:name="com.liquidmusic.player.TvReceiverActivity" android:exported="false" android:screenOrientation="landscape" android:theme="@style/DefaultLight_Modern" />\n</application>')
    s=s.replace('</manifest>','<uses-feature android:name="android.software.leanback" android:required="true" />\n<uses-feature android:name="android.hardware.touchscreen" android:required="false" />\n<uses-feature android:name="android.hardware.microphone" android:required="false" />\n</manifest>')
    return replace(s,'<application','<queries><package android:name="com.google.android.apps.chromecast.app" /></queries>\n<application')
change(manifest,modify_manifest)
shutil.copyfile(root/'integration/liquid_icon.xml',proj/'Resources'/'drawable'/'liquid_icon.xml')
shutil.copyfile(root/'integration/liquid_mini.xml',proj/'Resources'/'drawable'/'liquid_mini.xml')
(proj/'Resources'/'drawable-xhdpi').mkdir(exist_ok=True)
shutil.copyfile(root/'integration/lm_tv_banner.png',proj/'Resources'/'drawable-xhdpi'/'lm_tv_banner.png')
# Start directly in Seeker's existing home/search/transfers/browse navigation.
main=proj/'Main'/'MainActivity.cs'
def modify_main(s):
    s=replace(s,' * Copyright 2021 Seeker',' * Copyright 2021 Seeker\n * Copyright 2026 Liquid Music contributors\n * Modified: integrated music navigation and persistent now-playing strip.')
    s=replace(s,'navigation.SetOnNavigationItemSelectedListener(this);','''navigation.SetOnNavigationItemSelectedListener(this);
            FindViewById(Resource.Id.liquid_mini).Click += (sender, args) => OpenLiquidPlayer();
            FindViewById(Resource.Id.liquid_mini_cast).Click += (sender, args) => { var i = new Intent(); i.SetClassName(PackageName, "com.liquidmusic.player.MainActivity"); i.PutExtra("cast_visuals", true); StartActivity(i); };
            FindViewById(Resource.Id.liquid_mini_play).Click += (sender, args) =>
            {
                var pref = GetSharedPreferences("liquid_music", Android.Content.FileCreationMode.Private);
                if (pref.GetString("track", "") == "") { OpenLiquidPlayer(); return; }
                var command = new Intent("com.liquidmusic.player.TOGGLE");
                command.SetPackage(PackageName);
                SendBroadcast(command);
                new Handler(Looper.MainLooper).PostDelayed(UpdateLiquidMini, 250);
            };''')
    s=replace(s,'public bool OnNavigationItemSelected(IMenuItem item)\n        {','''private void OpenLiquidPlayer()
        {
            var i = new Intent();
            i.SetClassName(PackageName, "com.liquidmusic.player.MainActivity");
            StartActivity(i);
        }

        private void UpdateLiquidMini()
        {
            if (IsDestroyed) return;
            var pref = GetSharedPreferences("liquid_music", Android.Content.FileCreationMode.Private);
            var label = FindViewById<TextView>(Resource.Id.liquid_mini_title);
            var play = FindViewById<Button>(Resource.Id.liquid_mini_play);
            if (label != null) label.Text = pref.GetString("track", "Your music library");
            if (play != null) play.Text = pref.GetBoolean("playing", false) ? "Ⅱ" : "▶";
        }

        protected override void OnResume()
        {
            base.OnResume();
            UpdateLiquidMini();
            var pref = GetSharedPreferences("liquid_music", Android.Content.FileCreationMode.Private);
            var destination = pref.GetString("nav", "");
            if (destination == "search" || destination == "downloads" || destination == "home" || destination == "browse")
            {
                pref.Edit().Remove("nav").Apply();
                pager?.SetCurrentItem(destination == "search" ? 1 : destination == "downloads" ? 2 : destination == "browse" ? 3 : 0, false);
            }
        }

        public bool OnNavigationItemSelected(IMenuItem item)
        {''')
    s=replace(s,'case Resource.Id.navigation_home:\n                    pager.SetCurrentItem(0, false);','''case Resource.Id.navigation_liquid_music:
                    OpenLiquidPlayer();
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
                    playFileIntent.SetClassName(this.Context.PackageName, "com.liquidmusic.player.MainActivity");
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
                android:src="@drawable/liquid_icon" android:contentDescription="LM Pastel"/>
            <LinearLayout android:layout_width="0dp" android:layout_height="wrap_content"
                android:layout_weight="1" android:orientation="vertical" android:paddingStart="10dp">
                <TextView android:id="@+id/liquid_mini_title" android:layout_width="match_parent"
                    android:layout_height="wrap_content" android:ellipsize="end" android:maxLines="1"
                    android:text="Your music library" android:textColor="#34304B" android:textStyle="bold" android:textSize="15sp"/>
                <TextView android:layout_width="match_parent" android:layout_height="wrap_content"
                    android:text="LIQUID  /  NOW PLAYING" android:textColor="#68617E" android:textSize="10sp"/>
            </LinearLayout>
            <Button android:id="@+id/liquid_mini_cast" android:layout_width="58dp" android:layout_height="48dp" android:text="Cast" android:textColor="#34304B" android:backgroundTint="#D7E8FC" android:contentDescription="Cast live visuals"/>\n            <Button android:id="@+id/liquid_mini_play" android:layout_width="52dp"
                android:layout_height="48dp" android:text="▶" android:textColor="#34304B"
                android:backgroundTint="#C9EEE0" android:contentDescription="Play or pause"/>
        </LinearLayout>
        <com.google.android.material.bottomnavigation.BottomNavigationView''')
change(layout,modify_layout)
change(proj/'Resources'/'menu'/'navigation_menu.xml',lambda s:replace(s,'</menu>','''    <item android:id="@+id/navigation_liquid_music"
        android:icon="@drawable/liquid_icon" android:title="Music"/>
</menu>'''))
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

# Dedicated TV launch surface in addition to the normal Android activity filter.
source=main.read_text(encoding="utf-8")
match=re.search(r'^    \[Activity\([^\n]+\)\]$',source,re.M)
assert match, "main launcher attribute missing"
line=match.group(0).replace('Label = "LM Pastel"', 'Label = "LM Pastel TV"')
source=source[:match.start()]+line+'\n    [IntentFilter(new[] { "android.intent.action.MAIN" }, Categories = new[] { "android.intent.category.LEANBACK_LAUNCHER" })]'+source[match.end():]
main.write_text(source,encoding="utf-8")
