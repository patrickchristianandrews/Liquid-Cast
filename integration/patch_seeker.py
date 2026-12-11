from pathlib import Path
import re, shutil, sys
from xml.etree import ElementTree as ET
src=Path(sys.argv[1]); root=Path(sys.argv[2]); proj=src/'Seeker'
# Keep the actual upstream Soulseek implementation. Add a Java activity to its APK.
java=proj/'LiquidPlayer'/'MainActivity.java'
java.parent.mkdir(exist_ok=True)
shutil.copyfile(root/'app/src/main/java/com/liquidmusic/player/MainActivity.java',java)
shutil.copyfile(root/'app/libs/projectM-TV-core.aar',proj/'LiquidPlayer'/'projectM.aar')
cs=proj/'Seeker.csproj'
s=cs.read_text(encoding='utf-8-sig')
s=s.replace('</Project>', '''  <ItemGroup>
    <AndroidLibrary Include="LiquidPlayer/projectM.aar" Bind="false" />
    <AndroidJavaSource Include="LiquidPlayer/MainActivity.java" />
  </ItemGroup>
</Project>''')
cs.write_text(s,encoding='utf-8')
manifest=proj/'Properties'/'AndroidManifest.xml'
s=manifest.read_text(encoding='utf-8-sig')
s=s.replace('package="com.companyname.andriodapp1"','package="com.liquidmusic.player"').replace('android:versionCode="152"','android:versionCode="153"').replace('android:versionName="3.15.1"','android:versionName="0.2"').replace('android:label="@string/app_name"','android:label="Liquid Music"')
s=s.replace('</application>', '<activity android:name="com.liquidmusic.player.MainActivity" android:exported="false" android:theme="@android:style/Theme.Material.NoActionBar" android:configChanges="orientation|screenSize|keyboardHidden" />\n</application>')
s=s.replace('</manifest>','<uses-permission android:name="android.permission.RECORD_AUDIO" />\n<uses-permission android:name="android.permission.MODIFY_AUDIO_SETTINGS" />\n<uses-feature android:glEsVersion="0x00030000" android:required="true" />\n</manifest>')
manifest.write_text(s,encoding='utf-8')
main=proj/'Main'/'MainActivity.cs'
s=main.read_text(encoding='utf-8-sig')
assert 'MainLauncher = true' in s
s=s.replace('MainLauncher = true','MainLauncher = false',1)
main.write_text(s,encoding='utf-8')
shutil.copyfile(root/'integration/LiquidHome.cs',proj/'LiquidHome.cs')
tr=proj/'Transfers'/'TransfersFragment.cs'
s=tr.read_text(encoding='utf-8-sig')
needle='this.StartActivity(playFileIntent);'
assert needle in s
s=s.replace(needle,'''if (playFileIntent.Type != null && playFileIntent.Type.StartsWith("audio/", System.StringComparison.OrdinalIgnoreCase))
                    playFileIntent.SetClassName(this.Context.PackageName, "com.liquidmusic.player.MainActivity");
                this.StartActivity(playFileIntent);''',1)
tr.write_text(s,encoding='utf-8')
print('Seeker overlay applied: real client, local music activity, internal transfer playback')
