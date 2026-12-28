#!/usr/bin/env python3
"""
Turns a checkout of Zalith Launcher 2 into "Synapse Craft": an unofficial, re-skinned build.

  python3 craft/apply_synapse_skin.py <path to the Zalith Launcher 2 checkout>

What it changes: the name and package id, the colours and default theme, the logo and icons, the update/info
links, it compiles Synapse's game library into the same app (Synapse is the app you open, Minecraft is a tab), and it adds an always-visible "unofficial modified version" card, as Zalith's licence terms require.
What it never does: remove Zalith's copyright notices, licence headers or credits.
Every edit asserts that the text it expects is there, so the build stops loudly if upstream changes.
"""
import pathlib
import re
import shutil
import sys

root = pathlib.Path(sys.argv[1]).resolve()
mod = root / 'ZalithLauncher'
craft = pathlib.Path(__file__).resolve().parent
src = mod / 'src/main/java/com/movtery/zalithlauncher'
res = mod / 'src/main/res'

NAME = 'Synapse Craft'
REPO = 'https://github.com/gurnoorg974-ops/Synapse-Gaming'
UPSTREAM = 'https://github.com/ZalithLauncher/ZalithLauncher2'


def read(p):
    return p.read_text(encoding='utf-8')


def write(p, s):
    p.write_text(s, encoding='utf-8')


def replace_once(p, old, new):
    s = read(p)
    assert s.count(old) == 1, f'{p.name}: expected exactly one match for {old[:60]!r}, found {s.count(old)}'
    write(p, s.replace(old, new))


# 1. Name, short name, links, version
props = mod / 'gradle.properties'
s = read(props)
for key, val in {
    'launcher_name': 'SynapseCraft',
    'launcher_app_name': NAME,
    'launcher_short_name': 'Craft',
    'url_home': REPO,
    'launcher_version_name': '2.9.3-synapse',
}.items():
    s, n = re.subn(rf'^{key}=.*$', f'{key}={val}', s, flags=re.M)
    assert n == 1, f'gradle.properties: {key} not found'
write(props, s)

# 2. Package id (the code namespace stays as it is, so no source is renamed)
gradle = mod / 'build.gradle.kts'
replace_once(gradle, '        applicationId = zalithPackageName\n', '        applicationId = "com.synapse.gaming.craft"\n')
replace_once(gradle, '        applicationIdSuffix = ".v2"\n', '')

# 3. Colours: the default theme becomes the Synapse palette (dark, yellow + cyan + magenta)
dark = {
    'primary': 'FCEE0A', 'onPrimary': '1F1C00', 'primaryContainer': '4A4500', 'onPrimaryContainer': 'FFF66B',
    'secondary': '00F0FF', 'onSecondary': '00363A', 'secondaryContainer': '004F55', 'onSecondaryContainer': '7DF9FF',
    'tertiary': 'FF2A6D', 'onTertiary': '4D0019', 'tertiaryContainer': '7A0030', 'onTertiaryContainer': 'FFB2C5',
    'background': '0A0A0F', 'onBackground': 'EDEDF2', 'surface': '0A0A0F', 'onSurface': 'EDEDF2',
    'surfaceVariant': '1B1B26', 'onSurfaceVariant': 'C2C2D0', 'outline': '8A8A9A', 'outlineVariant': '33333F',
    'scrim': '000000', 'inverseSurface': 'EDEDF2', 'inverseOnSurface': '1B1B22', 'inversePrimary': '6E6500',
    'surfaceDim': '0A0A0F', 'surfaceBright': '2A2A36', 'surfaceContainerLowest': '06060A',
    'surfaceContainerLow': '111118', 'surfaceContainer': '15151D', 'surfaceContainerHigh': '1C1C26',
    'surfaceContainerHighest': '242430',
}
color_kt = src / 'ui/theme/Color.kt'
s = read(color_kt)
for name, hexv in dark.items():
    pat = rf'^(val {name}Dark = ColorTheme\()Color\(0x[0-9A-Fa-f]{{8}}\)'
    s, n = re.subn(pat, rf'\1Color(0xFF{hexv})', s, count=1, flags=re.M)
    assert n == 1, f'Color.kt: {name}Dark not found'
write(color_kt, s)

settings_kt = src / 'setting/LauncherSettings.kt'
replace_once(settings_kt,
             'if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) ColorThemeType.DYNAMIC\n        else ColorThemeType.EMBERMIRE',
             'ColorThemeType.EMBERMIRE')
replace_once(settings_kt, 'enumSetting("launcherDarkMode", DarkMode.FollowSystem)', 'enumSetting("launcherDarkMode", DarkMode.Enable)')
for f in res.glob('values*/strings.xml'):
    s = read(f)
    s2 = re.sub(r'(<string name="theme_color_embermire">)[^<]*(</string>)', r'\1Synapse\2', s)
    if s2 != s:
        write(f, s2)

# 4. Logo and icons
shutil.copy(craft / 'assets/img_launcher.png', res / 'drawable/img_launcher.png')
shutil.copy(craft / 'assets/ic_launcher_foreground.xml', res / 'drawable/ic_launcher_foreground.xml')
shutil.copy(craft / 'assets/ic_launcher_monochrome.xml', res / 'drawable/ic_launcher_monochrome.xml')
write(res / 'values/ic_launcher_background.xml',
      '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    <color name="ic_launcher_background">#0A0A0F</color>\n</resources>\n')

# 5. Links: this fork has its own project page, and must never fetch or offer upstream's updates or notices
urls = src / 'path/UrlManager.kt'
replace_once(urls, f'const val URL_PROJECT: String = "{UPSTREAM}"', f'const val URL_PROJECT: String = "{REPO}"')
replace_once(urls, 'const val URL_PROJECT_INFO: String = "https://api.github.com/repos/ZalithLauncher/Zalith-Info/contents"',
             'const val URL_PROJECT_INFO: String = "https://api.github.com/repos/gurnoorg974-ops/Synapse-Gaming/contents/craft-info"')
replace_once(urls, 'const val URL_PROJECT_INFO_GITEE: String = "https://gitee.com/movtery/Zalith-Info/raw/main"',
             'const val URL_PROJECT_INFO_GITEE: String = "https://raw.githubusercontent.com/gurnoorg974-ops/Synapse-Gaming/main/craft-info"')
replace_once(urls, 'const val URL_PROJECT_INFO_MIAWA: String = "https://repo.miawa.cn/zalith-info"',
             'const val URL_PROJECT_INFO_MIAWA: String = "https://raw.githubusercontent.com/gurnoorg974-ops/Synapse-Gaming/main/craft-info"')

# 6. The "unofficial modified version" notice, always shown on the home screen and not closable
cards = src / 'ui/screens/content/home/HomeCards.kt'
replace_once(cards, '        if (BuildConfig.DEBUG) {\n            add(debugWarningCard())\n        }',
             '        add(unofficialCard())\n        if (BuildConfig.DEBUG) {\n            add(debugWarningCard())\n        }')
card = '''    /**
     * Synapse Craft: shown on every build. Zalith's licence terms require modified versions to say so clearly.
     */
    private fun unofficialCard() = SystemCard(id = "system_unofficial_modified") {
        BackgroundCard(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Unofficial modified version",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "${BuildKeys.LAUNCHER_NAME} is an unofficial modified version of Zalith Launcher 2 by MovTery and contributors, " +
                        "released under GPL-3.0. It is not made, endorsed or supported by the Zalith team. " +
                        "Original project: ''' + UPSTREAM + '''. " +
                        "Minecraft is a trademark of Mojang Synergies AB.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }

'''
anchor = '    /**\n     * debug版本关不掉的警告'
s = read(cards)
assert s.count(anchor) == 1, 'HomeCards.kt: debug warning anchor not found'
write(cards, s.replace(anchor, card + anchor))

# 7. One app: Synapse's whole game library is compiled into this build, and Aether (Minecraft) sits inside it as a tab.
#    Synapse is the app you open. Its Minecraft tab opens the launcher, and the launcher's home screen links back.
synapse_app = craft.parent / 'app/src/main'
syn_src = synapse_app / 'java/com/synapse/gaming'
assert syn_src.is_dir(), 'Synapse sources not found next to the craft folder'
dest_src = src.parent.parent / 'synapse/gaming'
dest_src.mkdir(parents=True, exist_ok=True)
for f in syn_src.glob('*.kt'):
    shutil.copy(f, dest_src / f.name)

# a second provider cannot share androidx's FileProvider class name with Zalith's, so Synapse gets its own subclass
write(dest_src / 'SynapseFileProvider.kt',
      'package com.synapse.gaming\n\nimport androidx.core.content.FileProvider\n\nclass SynapseFileProvider : FileProvider()\n')

# the Aether tab
write(dest_src / 'Minecraft.kt', """package com.synapse.gaming

import android.content.ComponentName
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** The launcher screens. Set by the activity that hosts them, so they live inside the Minecraft tab. */
object SynapseHost {
    var minecraft: (@Composable () -> Unit)? = null
}

@Composable
fun MinecraftScreen() {
    val ctx = LocalContext.current
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            "Aether",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            "Aether plays Minecraft: Java Edition on this device. Sign in with your own Minecraft account. The game itself downloads from Mojang, it is not included in this app.",
            color = MaterialTheme.colorScheme.onBackground
        )
        Button(
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                ctx.startActivity(
                    Intent().setComponent(ComponentName(ctx.packageName, "com.movtery.zalithlauncher.ui.activities.SplashActivity"))
                )
            }
        ) { Text("Open Minecraft") }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Unofficial modified version", style = MaterialTheme.typography.titleMedium)
                Text(
                    "The Minecraft launcher in this app is an unofficial modified version of Zalith Launcher 2 by MovTery and contributors, " +
                        "released under GPL-3.0. It is not made, endorsed or supported by the Zalith team. " +
                        "Original project: """ + UPSTREAM + """. Minecraft is a trademark of Mojang Synergies AB.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}
""")

main_kt = dest_src / 'MainActivity.kt'
replace_once(main_kt, 'import androidx.compose.material.icons.filled.Settings\n', 'import androidx.compose.material.icons.filled.PlayArrow\nimport androidx.compose.material.icons.filled.Settings\n')
replace_once(main_kt, '    Settings("Settings", Icons.Default.Settings)\n}',
             '    Aether("Aether", Icons.Default.PlayArrow),\n    Settings("Settings", Icons.Default.Settings)\n}')
replace_once(main_kt, '                Tab.Lab -> LabScreen()\n', '                Tab.Lab -> LabScreen()\n                Tab.Aether -> { val mc = SynapseHost.minecraft; if (mc != null) mc() else MinecraftScreen() }\n')

# resources Synapse's screens need (renamed so they cannot collide with Zalith's files)
(res / 'xml').mkdir(exist_ok=True)
shutil.copy(synapse_app / 'res/values/colors.xml', res / 'values/synapse_colors.xml')
shutil.copy(synapse_app / 'res/values/themes.xml', res / 'values/synapse_themes.xml')
(res / 'values-v31').mkdir(exist_ok=True)
assert not (res / 'values-v31/synapse_themes.xml').exists()
shutil.copy(synapse_app / 'res/values-v31/themes.xml', res / 'values-v31/synapse_themes.xml')
shutil.copy(synapse_app / 'res/xml/file_paths.xml', res / 'xml/synapse_file_paths.xml')

# build: LibretroDroid (Synapse's built-in player), icons, and shared native libraries
replace_once(gradle, '"**/libbytehook.so")', '"**/libbytehook.so", "**/libc++_shared.so")')
s = read(gradle)
s, n = re.subn(r'^dependencies \{\n', '// LibretroDroid drags in an old Kotlin runtime whose classes Zalith already has (parcelize), which fails the build\n'
               'configurations.configureEach {\n    exclude(group = "org.jetbrains.kotlin", module = "kotlin-android-extensions-runtime")\n}\n\n'
               'dependencies {\n    implementation("com.github.Swordfish90:LibretroDroid:0.12.0")\n'
               '    implementation("androidx.compose.material:material-icons-core:1.7.8")\n', s, count=1, flags=re.M)
assert n == 1, 'build.gradle.kts: dependencies block not found'
write(gradle, s)

# manifest: Zalith's startup screen stays the entry point (it sets up the game files), then hands over to Synapse
manifest = mod / 'src/main/AndroidManifest.xml'
s = read(manifest)
s, n = re.subn(r'(<manifest[^>]*>)', r'\1\n    <uses-permission android:name="android.permission.REQUEST_INSTALL_PACKAGES" />', s, count=1)
assert n == 1
cfg = 'android:configChanges="orientation|screenSize|keyboardHidden|keyboard|smallestScreenSize|screenLayout|uiMode"'
block = f"""
        <!-- Synapse -->
        <activity android:name="com.synapse.gaming.MainActivity" android:exported="false"
            android:theme="@style/Theme.Synapse" />
        <activity android:name="com.synapse.gaming.PlayerActivity" android:exported="false"
            android:screenOrientation="sensorLandscape" {cfg}
            android:theme="@style/Theme.Synapse" />
        <activity android:name="com.synapse.gaming.CloudActivity" android:exported="false" {cfg}
            android:hardwareAccelerated="true" android:theme="@style/Theme.Synapse" />
        <activity android:name="com.synapse.gaming.EmulatorsActivity" android:exported="false"
            android:theme="@style/Theme.Synapse" />
        <activity android:name="com.synapse.gaming.DriversActivity" android:exported="false"
            android:theme="@style/Theme.Synapse" />
        <provider android:name="com.synapse.gaming.SynapseFileProvider" android:authorities="${{applicationId}}.files"
            android:exported="false" android:grantUriPermissions="true">
            <meta-data android:name="android.support.FILE_PROVIDER_PATHS" android:resource="@xml/synapse_file_paths" />
        </provider>
"""
assert s.count('</application>') == 1
s = s.replace('    </application>', block + '    </application>')
write(manifest, s)


# 8. Zalith's activity now draws Synapse's app, with Zalith's own screens as the Minecraft tab
host = src / 'ui/activities/MainActivity.kt'
replace_once(host, '        setContent {\n            ZalithLauncherTheme(',
             '        val zalithContent: @androidx.compose.runtime.Composable () -> Unit = {\n            ZalithLauncherTheme(')
replace_once(host, """                    confirmResult = {
                        vulkanCheckerViewModel.resumeCont()
                    }
                )
            }
        }
""", """                    confirmResult = {
                        vulkanCheckerViewModel.resumeCont()
                    }
                )
            }
        }

        // Synapse is the app. The launcher above is its Minecraft tab.
        com.synapse.gaming.ThemeState.load(this)
        com.synapse.gaming.SynapseHost.minecraft = zalithContent
        setContent {
            com.synapse.gaming.SynapseTheme { com.synapse.gaming.SynapseApp() }
        }
""")

# 9. Drivers installed from Synapse's driver screen show up in Aether's Vulkan driver list
dpm = src / 'game/plugin/driver/DriverPluginManager.kt'
replace_once(dpm, """                isLauncher = true
            )
        )
""", """                isLauncher = true
            )
        )
        // Drivers installed from Synapse's driver screen
        runCatching {
            java.io.File(context.filesDir, "aether-drivers").listFiles()?.filter { it.isDirectory }?.forEach { dir ->
                val meta = java.io.File(dir, "meta.json")
                if (!meta.isFile) return@forEach
                val json = org.json.JSONObject(meta.readText())
                val lib = json.optString("libraryName").ifBlank { DEFAULT_DRIVER_LIB }
                if (!java.io.File(dir, lib).isFile) return@forEach
                driverList.add(
                    Driver(
                        id = "synapse:" + dir.name,
                        appName = "Synapse",
                        appVersion = json.optString("driverVersion"),
                        name = json.optString("name").ifBlank { dir.name },
                        summary = json.optString("description").ifBlank { null },
                        path = dir.absolutePath,
                        isLauncher = false,
                        lib = lib,
                        gpu = DriverGpu.ADRENO
                    )
                )
            }
        }
""")

print('Synapse skin applied to', root)
