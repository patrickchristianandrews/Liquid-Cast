"""Apply LM Pastel's original iPhone integration to the pinned AnimaSeek source. GPLv3."""
from pathlib import Path
import base64, plistlib, shutil, sys
root=Path(sys.argv[1]); overlay=Path(__file__).resolve().parent; ios=root/'Seeker.iOS'
def change(p,old,new):
 s=p.read_text(encoding='utf-8-sig'); assert old in s, f'anchor missing: {p}: {old[:60]}'; p.write_text(s.replace(old,new,1),encoding='utf-8')
# Only new library tab; existing Soulseek screens, user data, and protocol remain intact.
p=ios/'UI/App/AppRoute.cs'
change(p,'Browse = 3,','Browse = 3,\n\n    Music = 4,')
change(p,'AppTab.Browse => "browse_tab",','AppTab.Browse => "browse_tab",\n        AppTab.Music => "LmMusicTab",')
change(p,'AppTab.Browse => "folder",','AppTab.Browse => "folder",\n        AppTab.Music => "music.note.list",')
change(p,'AppTab.Browse => "folder.fill",','AppTab.Browse => "folder.fill",\n        AppTab.Music => "music.note.list",')
p=ios/'UI/App/AppCoordinator.cs'
change(p,'factory.RegisterDestination<AppRoute.Settings>(','''factory.RegisterRoot(AppTab.Music, _ => new AnimaSeek.iOS.Liquid.LiquidPlayerView(AppCompositionRoot.FileSystem.DocumentsPath, AppCompositionRoot.FileSystem.ApplicationSupportPath));
        factory.RegisterDestination<AppRoute.Settings>(''')
change(p,'window.MakeKeyAndVisible();','''window.MakeKeyAndVisible();
        #if MOCK
        if (Environment.GetEnvironmentVariable("LM_PASTEL_TEST_MUSIC") == "1") rootTabs.SelectTab(AppTab.Music);
        #endif''')
p=ios/'UI/App/RootTabBarController.cs';change(p,'TabBar.AccessibilityIdentifier =','TabBar.TintColor = AnimaSeek.iOS.Liquid.LiquidTheme.Accent;\n        TabBar.AccessibilityIdentifier =')
change(p,'navigation.NavigationBar.PrefersLargeTitles = true;','navigation.NavigationBar.PrefersLargeTitles = true;\n        navigation.NavigationBar.TintColor = AnimaSeek.iOS.Liquid.LiquidTheme.Accent;')
p=ios/'Seeker.iOS.csproj';change(p,'<ApplicationTitle>AnimaSeek</ApplicationTitle>','<ApplicationTitle>LM Pastel</ApplicationTitle>');change(p,'<ApplicationDisplayVersion>3.7.4</ApplicationDisplayVersion>','<ApplicationDisplayVersion>0.8.1</ApplicationDisplayVersion>');change(p,'<ApplicationVersion>136</ApplicationVersion>','<ApplicationVersion>181</ApplicationVersion>');change(p,'</Project>','''  <ItemGroup>
    <PackageReference Include="TagLibSharp" Version="2.3.0" />
    <TrimmerRootAssembly Include="TagLibSharp" />
    <_ILLinkSuppressions Include="$(MSBuildProjectDirectory)/TagLibSharp.TrimSuppressions.xml" />
    <BundleResource Include="../TagLibSharp-LGPL-2.1.txt" LogicalName="TagLibSharp-LGPL-2.1.txt" />
    <BundleResource Include="../LM-PASTEL-NOTICE.txt" LogicalName="LM-PASTEL-NOTICE.txt" />
  </ItemGroup>
</Project>''')
# Bundle identifiers are changed consistently, including background tasks and URL names.
for p in [ios/'Info.plist',ios/'Seeker.iOS.csproj',*ios.rglob('*.cs')]:
 s=p.read_text(encoding='utf-8-sig'); t=s.replace('com.animaseek.app','com.liquidmusic.player.iphone');
 if t!=s:p.write_text(t,encoding='utf-8')
p=ios/'Info.plist';d=plistlib.loads(p.read_bytes());d['CFBundleName']='LM Pastel';d['CFBundleDisplayName']='LM Pastel';d['CFBundleShortVersionString']='0.8.1';d['CFBundleVersion']='181';d['UIDeviceFamily']=[1];d['UIBackgroundModes']=list(dict.fromkeys(d['UIBackgroundModes']+['audio']));d['NSLocalNetworkUsageDescription']='LM Pastel uses the local network for direct Soulseek connections and to send visualizer frames to a nearby television.';d['NSPhotoLibraryAddUsageDescription']='LM Pastel saves a profile picture only when requested.';p.write_bytes(plistlib.dumps(d,sort_keys=False))
p=root/'Common/Localization/StringResources.resx';s=p.read_text();s=s.replace('<value>AnimaSeek</value>','<value>LM Pastel</value>',1);s=s.replace('</root>','  <data name="LmMusicTab" xml:space="preserve"><value>Music</value></data>\n</root>');s=s.replace('Files › On My iPhone › AnimaSeek','Files › On My iPhone › LM Pastel').replace('About AnimaSeek','About LM Pastel').replace('AnimaSeek logo','LM Pastel logo');s=s.replace('AnimaSeek is a free, open-source, native iPhone client for the Soulseek network. It has no ads or paid features.','LM Pastel – Liquid Music combines a native music player with the AnimaSeek / Seeker Soulseek client. The network client and LM Pastel modifications are open source; see the bundled notices.');p.write_text(s)
# Keep the existing about screen and legal routes, point the source link to the actual modified source.
p=ios/'UI/Screens/About/AboutViewController.cs';change(p,'https://github.com/alexandreteles/AnimaSeek','https://github.com/patrickchristianandrews/Liquid-Cast/tree/lm-pastel-iphone-native')
# Original LM Pastel Android icon, not the upstream AnimaSeek brand art.
icon=base64.b64decode((overlay/'icon.png.b64').read_text());
for dirname in ['AppIcon.appiconset','LaunchLogo.imageset','LaunchLockup.imageset','AnimaSeekMark.imageset']:
 for p in (ios/'Assets.xcassets'/dirname).glob('*.png'):p.write_bytes(icon)
for p in (ios/'Resources').glob('LaunchSplash@*.png'):p.write_bytes(icon)
p=ios/'LaunchScreen.storyboard';change(p,'red="0.027450980392156862" green="0.07450980392156863" blue="0.12941176470588237"','red="0.9764705882352941" green="0.9607843137254902" blue="1"')
shutil.copytree(overlay/'Liquid',ios/'Liquid',dirs_exist_ok=True)
shutil.copyfile(overlay/'TagLibSharp.TrimSuppressions.xml',ios/'TagLibSharp.TrimSuppressions.xml')
shutil.copyfile(overlay/'TagLibSharp-LGPL-2.1.txt',root/'TagLibSharp-LGPL-2.1.txt')
(root/'LM-PASTEL-NOTICE.txt').write_text('LM Pastel – Liquid Music, modified from AnimaSeek and Seeker.\nNot affiliated with Soulseek.NET or the Soulseek network.\nUpstream: https://github.com/alexandreteles/AnimaSeek\nModified source and build recipe: https://github.com/patrickchristianandrews/Liquid-Cast/tree/lm-pastel-iphone-native\nGPL-3.0; preserved upstream LICENSE, NOTICE and third-party notices.\nTagLibSharp 2.3.0: LGPL-2.1, https://github.com/mono/taglib-sharp\n')
print('LM Pastel overlay applied')
