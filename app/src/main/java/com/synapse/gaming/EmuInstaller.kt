package com.synapse.gaming

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

// Emulators Synapse can download from their official sources and hand to Android's installer.
private class EmuSpec(
    val id: String, val name: String, val note: String, val pkg: String,
    val fdroid: String?, val repo: String?
)

private val Installable = listOf(
    EmuSpec("dolphin", "Dolphin", "GameCube and Wii", "org.dolphinemu.dolphinemu", "org.dolphinemu.dolphinemu", null),
    EmuSpec("ppsspp", "PPSSPP", "PSP (Synapse also plays PSP games itself)", "org.ppsspp.ppsspp", "org.ppsspp.ppsspp", "hrydgard/ppsspp"),
    EmuSpec("azahar", "Azahar", "3DS", "org.azahar_emu.azahar", null, "azahar-emu/azahar")
)

private class StoreOnly(val name: String, val note: String, val storeUrl: String)

private val StoreOnlyList = listOf(
    StoreOnly("aX360e", "Xbox 360. It has no license that lets other apps hand it out, so Synapse only links to its Play Store page.", "market://details?id=aenu.ax360e.free"),
    StoreOnly("DuckStation", "PS1 (Synapse also plays PS1 games itself)", "market://details?id=com.github.stenzek.duckstation")
)

private fun isInstalled(ctx: Context, spec: EmuSpec) =
    ctx.packageManager.getLaunchIntentForPackage(spec.pkg) != null

private fun httpText(url: String): String {
    val conn = URL(url).openConnection() as HttpURLConnection
    conn.setRequestProperty("User-Agent", "SynapseGaming")
    conn.setRequestProperty("Accept", "application/json")
    conn.connectTimeout = 10000
    conn.readTimeout = 15000
    try {
        if (conn.responseCode != 200) throw IllegalStateException("HTTP ${conn.responseCode}")
        return conn.inputStream.bufferedReader().use { it.readText() }
    } finally {
        conn.disconnect()
    }
}

// Finds the newest APK: F-Droid first, then the project's GitHub releases
private suspend fun resolveApk(spec: EmuSpec): String? = withContext(Dispatchers.IO) {
    if (spec.fdroid != null) {
        try {
            val j = JSONObject(httpText("https://f-droid.org/api/v1/packages/${spec.fdroid}"))
            var code = j.optLong("suggestedVersionCode", 0L)
            if (code <= 0L) code = j.getJSONArray("packages").getJSONObject(0).getLong("versionCode")
            return@withContext "https://f-droid.org/repo/${spec.fdroid}_$code.apk"
        } catch (e: Exception) {
        }
    }
    if (spec.repo != null) {
        try {
            val arr = JSONArray(httpText("https://api.github.com/repos/${spec.repo}/releases?per_page=6"))
            for (i in 0 until arr.length()) {
                val assets = arr.getJSONObject(i).optJSONArray("assets") ?: continue
                for (k in 0 until assets.length()) {
                    val a = assets.getJSONObject(k)
                    val name = a.optString("name").lowercase()
                    if (name.endsWith(".apk") && "googleplay" !in name && "debug" !in name) {
                        return@withContext a.optString("browser_download_url")
                    }
                }
            }
        } catch (e: Exception) {
        }
    }
    null
}

private suspend fun downloadApk(ctx: Context, id: String, url: String, onProgress: (Float) -> Unit): File? =
    withContext(Dispatchers.IO) {
        try {
            val dir = File(ctx.cacheDir, "emu").apply { mkdirs() }
            val out = File(dir, "$id.apk")
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.setRequestProperty("User-Agent", "SynapseGaming")
            conn.connectTimeout = 10000
            conn.readTimeout = 20000
            val total = conn.contentLengthLong
            conn.inputStream.use { input ->
                out.outputStream().use { o ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    var last = -1
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        o.write(buf, 0, n)
                        done += n
                        if (total > 0) {
                            val pct = (done * 100 / total).toInt()
                            if (pct != last) {
                                last = pct
                                onProgress(done.toFloat() / total)
                            }
                        }
                    }
                }
            }
            conn.disconnect()
            out
        } catch (e: Exception) {
            null
        }
    }

private fun canInstallApps(ctx: Context): Boolean =
    Build.VERSION.SDK_INT < 26 || ctx.packageManager.canRequestPackageInstalls()

private fun askInstallPermission(ctx: Context) {
    Toast.makeText(ctx, "Allow Synapse to install apps, then press the button again.", Toast.LENGTH_LONG).show()
    ctx.startActivity(
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}

private fun openStore(ctx: Context, url: String) {
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        val id = url.substringAfter("id=", "")
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$id"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

class EmulatorsActivity : ComponentActivity() {
    private var resumeTick by mutableIntStateOf(0)
    private val queue = ArrayDeque<File>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemeState.load(this)
        setContent {
            SynapseTheme {
                Box(Modifier.fillMaxSize().background(SynBg)) {
                    AuroraBackground()
                    EmulatorsScreen(this@EmulatorsActivity, resumeTick) { finish() }
                }
            }
        }
    }

    // Android shows its own install screen for each app. Come back here and the next one opens.
    fun installFiles(files: List<File>) {
        queue.addAll(files)
        openNext()
    }

    private fun openNext() {
        val f = queue.removeFirstOrNull() ?: return
        val uri = FileProvider.getUriForFile(this, "$packageName.files", f)
        startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        )
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
        openNext()
    }
}

@Composable
private fun InfoCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SynCard),
        border = BorderStroke(1.dp, SynGlassRim), shape = GxShape
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
    }
}

@Composable
fun EmulatorsScreen(act: EmulatorsActivity, resumeTick: Int, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var progress by remember { mutableStateOf(mapOf<String, String>()) }
    var busy by remember { mutableStateOf(false) }
    // re-check which emulators are installed whenever we come back to this screen
    val installed = remember(resumeTick) { Installable.associate { it.id to isInstalled(ctx, it) } }

    fun setProgress(id: String, text: String) { progress = progress + (id to text) }

    suspend fun fetch(spec: EmuSpec): File? {
        setProgress(spec.id, "Looking for the download...")
        val url = resolveApk(spec)
        if (url == null) { setProgress(spec.id, "Could not find a download"); return null }
        val f = downloadApk(ctx, spec.id, url) { setProgress(spec.id, "Downloading ${(it * 100).toInt()}%") }
        setProgress(spec.id, if (f == null) "Download failed" else "Ready to install")
        return f
    }

    fun install(specs: List<EmuSpec>) {
        if (busy) return
        if (!canInstallApps(ctx)) { askInstallPermission(ctx); return }
        busy = true
        scope.launch {
            val files = mutableListOf<File>()
            for (s in specs) fetch(s)?.let { files.add(it) }
            busy = false
            if (files.isNotEmpty()) act.installFiles(files)
            else Toast.makeText(ctx, "Nothing could be downloaded. Check your connection.", Toast.LENGTH_LONG).show()
        }
    }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = onBack) { Text("Back") }
                Spacer(Modifier.width(12.dp))
                Text("Emulator installer", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
        }
        item {
            Text(
                "Downloads the official app for each emulator and opens Android's install screen for you. " +
                    "Android always asks you to confirm an install, so tap Install on each one.",
                color = SynMuted
            )
        }
        item {
            InfoCard {
                Text("Install everything", fontWeight = FontWeight.Bold)
                Text("Gets every emulator below that isn't installed yet.", color = SynMuted, style = MaterialTheme.typography.labelMedium)
                Button(onClick = { install(Installable.filter { installed[it.id] != true }) }, enabled = !busy) {
                    Text(if (busy) "Working..." else "Install all")
                }
            }
        }
        items(Installable.size) { i ->
            val s = Installable[i]
            val isIn = installed[s.id] == true
            InfoCard {
                Text(s.name, fontWeight = FontWeight.Bold)
                Text(s.note, color = SynMuted, style = MaterialTheme.typography.labelMedium)
                Text(
                    progress[s.id] ?: if (isIn) "Installed" else "Not installed",
                    color = if (isIn) SynYellow else SynMuted, style = MaterialTheme.typography.labelMedium
                )
                Button(onClick = { install(listOf(s)) }, enabled = !busy) { Text(if (isIn) "Reinstall" else "Install") }
            }
        }
        item { Text("From the store", fontWeight = FontWeight.Bold, color = SynMuted) }
        items(StoreOnlyList.size) { i ->
            val s = StoreOnlyList[i]
            InfoCard {
                Text(s.name, fontWeight = FontWeight.Bold)
                Text(s.note, color = SynMuted, style = MaterialTheme.typography.labelMedium)
                OutlinedButton(onClick = { openStore(ctx, s.storeUrl) }) { Text("Open store page") }
            }
        }
    }
}

@Composable
fun EmulatorInstallerCard() {
    val ctx = LocalContext.current
    Card(
        colors = CardDefaults.cardColors(containerColor = SynCard),
        border = BorderStroke(1.dp, SynGlassRim), shape = GxShape
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Separate emulator apps", fontWeight = FontWeight.Bold)
            Text(
                "Optional. Synapse plays most consoles itself. Use this for Xbox 360 or if a built-in emulator does not work for you.",
                color = SynMuted, style = MaterialTheme.typography.labelMedium
            )
            Button(onClick = { ctx.startActivity(Intent(ctx, EmulatorsActivity::class.java)) }) { Text("Open installer") }
        }
    }
}
