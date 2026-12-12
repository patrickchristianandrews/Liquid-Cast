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
shutil.copyfile(root/'app/src/main/java/com/liquidmusic/player/MusicCatalog.java',proj/'LiquidPlayer'/'MusicCatalog.java')
shutil.copyfile(root/'app/src/main/java/com/liquidmusic/player/TvOutput.java',proj/'LiquidPlayer'/'TvOutput.java')
shutil.copyfile(root/'app/src/main/java/com/liquidmusic/player/PastelCastOptions.java',proj/'LiquidPlayer'/'PastelCastOptions.java')
shutil.copyfile(root/'receiver/index.html',proj/'LiquidPlayer'/'lm_receiver.html')
shutil.copyfile(root/'app/libs/projectM-TV-core.aar',proj/'LiquidPlayer'/'projectM.aar')
change(proj/'Seeker.csproj',lambda s:replace(s,'</Project>','''  <ItemGroup>
    <AndroidLibrary Include="LiquidPlayer/projectM.aar" Bind="false" />
    <AndroidJavaSource Include="LiquidPlayer/MainActivity.java" />
    <AndroidJavaSource Include="LiquidPlayer/LiquidSignal.java" />
    <AndroidJavaSource Include="LiquidPlayer/MusicCatalog.java" />
    <AndroidJavaSource Include="LiquidPlayer/TvOutput.java" />
    <AndroidJavaSource Include="LiquidPlayer/PastelCastOptions.java" />
    <AndroidAsset Include="LiquidPlayer/lm_receiver.html" LogicalName="lm_receiver.html" />
    <PackageReference Include="Xamarin.GooglePlayServices.Cast.Framework" Version="121.5.0.2" />
  </ItemGroup>
</Project>'''))
manifest=proj/'Properties'/'AndroidManifest.xml'
def modify_manifest(s):
    s=s.replace('package="com.companyname.andriodapp1"','package="com.liquidmusic.player"').replace('android:versionCode="152"','android:versionCode="159"').replace('android:versionName="3.15.1"','android:versionName="0.6.2"').replace('android:label="@string/app_name"','android:label="LM Pastel"').replace('android:icon="@mipmap/ic_launcher"','android:icon="@drawable/liquid_icon"')
    s=replace(s,'</application>','<meta-data android:name="com.google.android.gms.cast.framework.OPTIONS_PROVIDER_CLASS_NAME" android:value="com.liquidmusic.player.PastelCastOptions" />\n<activity android:name="com.liquidmusic.player.MainActivity" android:exported="false" android:launchMode="singleTop" android:theme="@style/DefaultLight_Modern" android:configChanges="orientation|screenSize|keyboardHidden" />\n</application>')
    s=replace(s,'</manifest>','<uses-permission android:name="android.permission.RECORD_AUDIO" />\n<uses-permission android:name="android.permission.MODIFY_AUDIO_SETTINGS" />\n<uses-feature android:glEsVersion="0x00030000" android:required="true" />\n</manifest>')
    return replace(s,'<application','<queries><package android:name="com.google.android.apps.chromecast.app" /></queries>\n<application')
change(manifest,modify_manifest)
shutil.copyfile(root/'integration/liquid_icon.xml',proj/'Resources'/'drawable'/'liquid_icon.xml')
shutil.copyfile(root/'integration/liquid_mini.xml',proj/'Resources'/'drawable'/'liquid_mini.xml')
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
# Preserve the upstream theme system, but style the default light theme with Liquid's palette.
themes=proj/'Resources'/'values'/'themes.xml'
def modify_themes(s):
    start=s.index('<style name="DefaultLight"')
    end=s.index('</style>',start)
    chunk=s[start:end]
    vals={'colorSurface':'#F9F5FF','colorSurfaceLogin':'#F9F5FF','normalTextColor':'#34304B','normalTextColorNonTinted':'#34304B','cellback':'#FFFDFf','user_info_chip_background':'#E3F3EE','surface_variant1':'#E1D6FA','filterBottomSheetBackground':'#F1E9FA','pseudo_window_background_color':'#F9F5FF','cellTextColor':'#34304B','mainTextColor':'#65538F','navItemSelectedColor':'#34304B','navItemUnselectedColor':'#68617E','searchTabPillInactiveColor':'#E1D6FA','dialog_background':'#FFFFFDFF'}
    for key,val in vals.items():
        chunk=re.sub(r'(<item name="'+key+r'">).*?(</item>)',lambda m:m[1]+val+m[2],chunk,count=1,flags=re.S)
    chunk+='''    <item name="appBarColor">#E1D6FA</item>
        <item name="appBarIconColor">#34304B</item>
        <item name="appBarTextColor">#34304B</item>
        <item name="appBarHintColor">#68617E</item>
        <item name="appBarOverlayTheme">@style/AppTheme.AppBarOverlay.Light</item>
        <item name="actionModeTheme">@style/AppTheme.ActionModeOverlay.Light</item>
        <item name="whitePurpleForNavBar">#C9EEE0</item>
        <item name="android:windowLightStatusBar">true</item>
        <item name="android:windowLightNavigationBar" tools:targetApi="27">true</item>
        '''
    return s[:start]+chunk+s[end:]
change(themes,modify_themes)
change(proj/'Resources'/'values'/'colors.xml',lambda s:s.replace('#437eab','#7867A7').replace('#3498db','#8A75C2').replace('#1B3147','#E1D6FA').replace('#BAD3F2','#D7E8FC'))
change(proj/'Resources'/'values'/'strings.xml',lambda s:replace(s,'<string name="app_name">Seeker</string>','<string name="app_name">LM Pastel</string>'))
# Apply a coherent pastel theme across all Seeker activities, rather than reverting to legacy themes.
themeable=proj/'Main'/'ThemeableActivity.cs'
change(themeable,lambda s:replace(s,'UiHelpers.SetActivityTheme(this);','UiHelpers.SetActivityTheme(this);\n            SetTheme(Resource.Style.DefaultLight_Modern);'))
# Give modern chrome and common surface attributes the same palette as the player.
def pastel_modern(s):
    a=s.index('<style name="DefaultLight_Modern"'); b=s.index('</style>',a)
    chunk=s[a:b]
    vals={'appBarColor':'#E1D6FA','appBarIconColor':'#34304B','appBarTextColor':'#34304B','appBarHintColor':'#68617E','searchBarColor':'#FFFDFf','searchBarHighlightColor':'#C9EEE0','whitePurpleForNavBar':'#C9EEE0','navItemSelectedColor':'#34304B','navItemUnselectedColor':'#68617E','filterBottomSheetBackground':'#F1E9FA','roomStatusesColor':'#D7E8FC','checkCircleSelectedColor':'#7867A7','homeBadgeColor':'#7867A7'}
    for key,value in vals.items():
        chunk=re.sub(r'(<item name="'+key+r'">).*?(</item>)',lambda m:m[1]+value+m[2],chunk,count=1,flags=re.S)
    return s[:a]+chunk+s[b:]
change(themes,pastel_modern)
# Preserve all original menus and controls; apply consistent rounded inputs/cards.
styles=proj/'Resources'/'values'/'styles.xml'
change(styles,lambda s:s.replace('<item name="cornerSize">8dp</item>','<item name="cornerSize">18dp</item>').replace('<item name="cardCornerRadius">12dp</item>','<item name="cardCornerRadius">20dp</item>'))
print('Liquid v0.4: integrated pastel chrome, library, adaptive ProjectM and Liquid Flow')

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

# Explicit contrast for inherited platform and Material widgets on pastel surfaces.
def ensure_items(s,name,values):
    a=s.index('<style name="'+name+'"'); b=s.index('</style>',a)
    chunk=s[a:b]
    for k,v in values.items():
        pattern=r'(<item name="'+re.escape(k)+r'">).*?(</item>)'
        if re.search(pattern,chunk,flags=re.S):
            chunk=re.sub(pattern,lambda m:m[1]+v+m[2],chunk,count=1,flags=re.S)
        else: chunk+='\n        <item name="'+k+'">'+v+'</item>'
    return s[:a]+chunk+'\n    '+s[b:]
contrast={'android:textColorPrimary':'#34304B','android:textColorSecondary':'#504961','android:textColorHint':'#504961','android:colorControlNormal':'#504961','colorControlNormal':'#504961','colorOnSurface':'#34304B','colorOnSurfaceVariant':'#504961','colorOnBackground':'#34304B','colorPrimary':'#65538F','colorOnPrimary':'#FFFFFF','colorSecondary':'#65538F','colorOnSecondary':'#FFFFFF','colorSecondaryContainer':'#E1D6FA','colorOnSecondaryContainer':'#34304B','colorPrimaryContainer':'#E1D6FA','colorOnPrimaryContainer':'#34304B','colorSurface':'#F9F5FF','colorSurfaceVariant':'#EDE6F4','cellTextColorSubdued':'#504961','cellTextColorMoreSubdued':'#59526A','cellTextColorVerySubdued':'#655E76','mainTextColorHintedFlair':'#65538F'}
change(themes,lambda s:ensure_items(s,'DefaultLight',contrast))
def input_contrast(s):
    def update(m):
        t=m.group(0)
        for attr,val in [('android:textColor','#34304B'),('android:textColorHint','#504961')]:
            if re.search(r'\b'+re.escape(attr)+r'="[^"]*"',t): t=re.sub(r'\b'+re.escape(attr)+r'="[^"]*"',attr+'="'+val+'"',t)
            else: t=t.replace('>', ' '+attr+'="'+val+'">',1) if not t.endswith('/>') else t[:-2]+' '+attr+'="'+val+'"/>'
        return t
    return re.sub(r'<(?:EditText|androidx\.appcompat\.widget\.AppCompatEditText|com\.google\.android\.material\.textfield\.TextInputEditText)\b[^>]*>',update,s,flags=re.S)
for layout_path in [proj/'Resources'/'layout'/'login_viewflipper.xml',proj/'Resources'/'layout'/'edit_text_password_dialog_content.xml']:
    raw=layout_path.read_text(encoding='utf-8-sig')
    changed=input_contrast(raw)
    ET.fromstring(changed)
    layout_path.write_text(changed,encoding='utf-8')
# Dialog/menu typography uses the same high contrast colors as the login form.
def dialog_contrast(s):
    for name in ['SeekerBottomSheetDialog','AppTheme.AppBarOverlay.Light']:
        if '<style name="'+name+'"' in s:
            s=ensure_items(s,name,{'android:textColorPrimary':'#34304B','android:textColorSecondary':'#504961','android:textColorHint':'#504961','colorOnSurface':'#34304B','colorOnSurfaceVariant':'#504961'})
    return s
change(styles,dialog_contrast)
