package com.synapse.gaming

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.SharedPreferences
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

// Built-in cores we are testing for consoles that normally open an outside emulator app
val Console.expCore: String?
    get() = when (this) {
        Console.GAMECUBE, Console.WII -> "dolphin"
        Console.PS2 -> "play"
        Console.N3DS -> "citra"
        else -> null
    }

fun isExperimental(ctx: Context, c: Console): Boolean =
    ctx.getSharedPreferences("synapse", Context.MODE_PRIVATE).getBoolean("exp_${c.name}", false)

val FlaskIcon: ImageVector = ImageVector.Builder(
    name = "Flask", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f
).path(fill = SolidColor(Color.Black)) {
    moveTo(9f, 3f)
    horizontalLineTo(15f)
    verticalLineTo(4.5f)
    horizontalLineTo(14f)
    verticalLineTo(9.3f)
    lineTo(19.2f, 18.2f)
    curveTo(19.9f, 19.4f, 19f, 21f, 17.6f, 21f)
    horizontalLineTo(6.4f)
    curveTo(5f, 21f, 4.1f, 19.4f, 4.8f, 18.2f)
    lineTo(10f, 9.3f)
    verticalLineTo(4.5f)
    horizontalLineTo(9f)
    close()
}.build()

private val LabConsoles = listOf(Console.GAMECUBE, Console.WII, Console.PS2, Console.N3DS)

private suspend fun coreAvailable(core: String): Boolean = withContext(Dispatchers.IO) {
    try {
        val url = URL("https://buildbot.libretro.com/nightly/android/latest/arm64-v8a/${core}_libretro_android.so.zip")
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "HEAD"
        conn.connectTimeout = 6000
        conn.readTimeout = 6000
        val ok = conn.responseCode == 200
        conn.disconnect()
        ok
    } catch (e: Exception) {
        false
    }
}

private const val PROBE_PATH = ".github/workflows/x360-probe.yml"
private const val UP_PATH = ".github/workflows/upscaler-probe.yml"

private val UP_YAML = """
name: Upscaler probe
on: workflow_dispatch
permissions:
  contents: read
jobs:
  probe:
    runs-on: ubuntu-latest
    steps:
      - name: Get source
        run: git clone --depth 1 https://github.com/Swordfish90/LibretroDroid.git ld
      - name: Report
        run: |
          cd ld
          {
            echo '```'
            echo "### Top files"
            ls -a
            echo "### Shader and renderer files"
            find . \( -iname '*shader*' -o -iname '*video*' -o -iname '*render*' \) -not -path './.git/*' | head -40
            echo "### ShaderConfig"
            find . -name 'ShaderConfig.kt' | head -3 | xargs -r head -60
            echo "### License"
            find . -maxdepth 1 -iname 'LICENSE*'
            echo '```'
          } >> "${'$'}GITHUB_STEP_SUMMARY"
""".trimIndent()

private val PROBE_YAML = """
name: X360 probe
on: workflow_dispatch
permissions:
  contents: read
jobs:
  probe:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: 17
      - name: Get source
        run: git clone --depth 1 https://github.com/WinDroidEmulation/aX360e.git ax
      - name: Report
        run: |
          cd ax
          {
            echo '```'
            echo "### Top files"
            ls -a
            echo "### License files"
            find . -iname 'LICENSE*' -not -path './.git/*' | head -20
            echo "### CMake and manifest files"
            find . \( -name CMakeLists.txt -o -name AndroidManifest.xml \) -not -path './.git/*' | head -20
            echo "### app/build.gradle.bak"
            head -70 app/build.gradle.bak
            echo '```'
          } >> "${'$'}GITHUB_STEP_SUMMARY"
      - name: Try building it
        continue-on-error: true
        run: |
          cd ax
          cp app/build.gradle.bak app/build.gradle
          chmod +x gradlew
          ./gradlew assembleDebug --no-daemon
      - uses: actions/upload-artifact@v4
        if: always()
        with:
          name: ax360e-build
          path: ax/app/build/outputs/apk/**/*.apk
          if-no-files-found: ignore
""".trimIndent()

private fun copyText(ctx: Context, label: String, text: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(ctx, "Copied", Toast.LENGTH_SHORT).show()
}

@Composable
private fun LabRow(c: Console, available: Boolean?, prefs: SharedPreferences) {
    if (c.expCore == null) return
    var on by remember { mutableStateOf(prefs.getBoolean("exp_${c.name}", false)) }
    Card(
        colors = CardDefaults.cardColors(containerColor = SynCard),
        border = BorderStroke(1.dp, SynGlassRim), shape = GxShape
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(c.color.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) { ConsoleIcon(c, Modifier.size(28.dp), c.color) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(c.label, fontWeight = FontWeight.Bold)
                Text(
                    "Built-in test: " + when (available) {
                        true -> "emulator available"
                        false -> "emulator not found"
                        null -> "not checked yet"
                    },
                    color = SynMuted, style = MaterialTheme.typography.labelMedium
                )
            }
            Switch(
                checked = on, enabled = available != false,
                onCheckedChange = {
                    on = it
                    prefs.edit().putBoolean("exp_${c.name}", it).apply()
                }
            )
        }
    }
}

@Composable
fun LabScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { ctx.getSharedPreferences("synapse", Context.MODE_PRIVATE) }
    val status = remember { mutableStateMapOf<String, Boolean>() }
    var checking by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Lab", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            "Experimental built-in emulators. They may crash, run slowly, or not work at all. " +
                "If one fails, Synapse offers to open the outside emulator app instead.",
            color = SynMuted
        )
        OutlinedButton(onClick = {
            scope.launch {
                checking = true
                LabConsoles.mapNotNull { it.expCore }.distinct().forEach { status[it] = coreAvailable(it) }
                checking = false
            }
        }) { Text(if (checking) "Checking..." else "Check availability") }

        LabConsoles.forEach { c -> LabRow(c, c.expCore?.let { status[it] }, prefs) }

        Card(
            colors = CardDefaults.cardColors(containerColor = SynCard),
            border = BorderStroke(1.dp, SynGlassRim), shape = GxShape
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Xbox 360 (native)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text(
                    "Not available yet. No Xbox 360 engine can be built into Synapse today. " +
                        "The probe checks whether the open-source aX360e code can be merged. It runs on GitHub, not on your phone.",
                    color = SynMuted, style = MaterialTheme.typography.bodyMedium
                )
                listOf(
                    "Tap Copy probe below",
                    "In your repo: + > Create new file",
                    "Name it $PROBE_PATH (tap Copy file name)",
                    "Paste the probe and commit",
                    "Actions > X360 probe > Run workflow",
                    "Screenshot the Summary page and send it to Claude"
                ).forEachIndexed { i, step -> Text("${i + 1}.  $step", style = MaterialTheme.typography.bodyMedium) }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { copyText(ctx, "x360 probe", PROBE_YAML) }) { Text("Copy probe") }
                    OutlinedButton(onClick = { copyText(ctx, "file name", PROBE_PATH) }) { Text("Copy file name") }
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = SynCard),
            border = BorderStroke(1.dp, SynGlassRim), shape = GxShape
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Upscaler: SGSR / FSR", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text(
                    "Real Snapdragon Game Super Resolution or FSR needs a custom renderer, because the emulator library " +
                        "doesn't allow custom shaders. This probe lists how the library draws its picture so the change can be planned. " +
                        "Same steps as the Xbox 360 probe, with the file name below.",
                    color = SynMuted, style = MaterialTheme.typography.bodyMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { copyText(ctx, "upscaler probe", UP_YAML) }) { Text("Copy probe") }
                    OutlinedButton(onClick = { copyText(ctx, "file name", UP_PATH) }) { Text("Copy file name") }
                }
            }
        }
    }
}
