package com.synapse.gaming

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipInputStream
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.net.URL

class DriversActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemeState.load(this)
        setContent {
            SynapseTheme {
                Box(Modifier.fillMaxSize().background(SynBg)) {
                    AuroraBackground()
                    DriversScreen { finish() }
                }
            }
        }
    }
}

private class DriverItem(
    val file: String, val release: String, val owner: String, val date: String, val sizeMb: Float,
    val url: String, val families: Set<Int>, val note: String
)

private val Repos = listOf(
    "K11MCH1/AdrenoToolsDrivers",
    "whitebelyash/freedreno_turnip-CI",
    "JustCallMeJade/Turnip_drivers_adreno"
)

// Which Adreno families (6xx, 7xx, 8xx) the author says the driver supports
private fun families(text: String): Set<Int> {
    val t = text.lowercase()
    val set = mutableSetOf<Int>()
    for (f in 6..8) if ("${f}xx" in t) set += f
    return set
}

private fun noteOf(body: String): String =
    body.lines().map { it.trim().trim('•', '-', '*', ' ', '#') }.firstOrNull { it.length > 12 }?.take(140) ?: ""

private suspend fun fetchDrivers(): List<DriverItem> = withContext(Dispatchers.IO) {
    val out = mutableListOf<DriverItem>()
    for (repo in Repos) {
        try {
            val conn = URL("https://api.github.com/repos/$repo/releases?per_page=6").openConnection() as HttpURLConnection
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", "SynapseGaming")
            conn.connectTimeout = 8000
            conn.readTimeout = 10000
            if (conn.responseCode != 200) {
                conn.disconnect()
                continue
            }
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val arr = JSONArray(text)
            for (i in 0 until arr.length()) {
                val rel = arr.getJSONObject(i)
                val title = rel.optString("name").ifEmpty { rel.optString("tag_name") }
                val body = rel.optString("body")
                val date = rel.optString("published_at").take(10)
                val assets = rel.optJSONArray("assets") ?: continue
                for (j in 0 until assets.length()) {
                    val a = assets.getJSONObject(j)
                    val name = a.optString("name")
                    val lower = name.lowercase()
                    if (!lower.endsWith(".zip") || "qualcomm" in lower) continue
                    if ("turnip" !in lower && "turnip" !in title.lowercase() && "turnip" !in repo.lowercase()) continue
                    out += DriverItem(
                        name, title, repo.substringBefore('/'), date, a.optLong("size") / 1048576f,
                        a.optString("browser_download_url"), families("$name $title $body"), noteOf(body)
                    )
                }
            }
        } catch (e: Exception) {
        }
    }
    out.sortedByDescending { it.date }
}

private fun download(ctx: Context, item: DriverItem) {
    try {
        val dm = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val req = DownloadManager.Request(Uri.parse(item.url))
            .setTitle(item.file)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "Synapse-Turnip/${item.file}")
        dm.enqueue(req)
        Toast.makeText(ctx, "Downloading to Downloads/Synapse-Turnip", Toast.LENGTH_LONG).show()
    } catch (e: Exception) {
        Toast.makeText(ctx, "Couldn't start the download", Toast.LENGTH_LONG).show()
    }
}

@Composable
private fun GlassCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SynCard),
        border = BorderStroke(1.dp, SynGlassRim), shape = GxShape
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
    }
}

private val hasAether: Boolean by lazy {
    runCatching { Class.forName("com.movtery.zalithlauncher.ui.activities.MainActivity") }.isSuccess
}

private fun adviceFor(g: GpuInfo.Info): String = when (g.kind) {
    GpuInfo.Kind.ADRENO -> "Your Adreno GPU can use custom Turnip drivers. Pick one below."
    GpuInfo.Kind.MALI, GpuInfo.Kind.IMMORTALIS ->
        "Arm's Mali and Immortalis GPUs have no custom drivers on Android, so your phone's own driver is used. " +
            "If a game runs slowly, try another renderer in Aether > Settings > Renderer."
    GpuInfo.Kind.XCLIPSE ->
        "Samsung's Xclipse GPU only runs Samsung's own driver, so no custom driver exists for it. Your phone's own driver is used."
    GpuInfo.Kind.POWERVR ->
        "PowerVR GPUs have no custom drivers on Android, so your phone's own driver is used."
    GpuInfo.Kind.OTHER ->
        "We couldn't identify this graphics chip, so your phone's own driver is used."
}

private suspend fun installToAether(ctx: Context, d: DriverItem): String = withContext(Dispatchers.IO) {
    try {
        val tmp = File(ctx.cacheDir, "driver-download.zip")
        val conn = URL(d.url).openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = true
        conn.connectTimeout = 15000
        conn.readTimeout = 30000
        conn.inputStream.use { input -> tmp.outputStream().use { out -> input.copyTo(out) } }
        val id = d.file.removeSuffix(".zip").replace(Regex("[^A-Za-z0-9._-]"), "_")
        val dir = File(ctx.filesDir, "aether-drivers/$id")
        dir.deleteRecursively()
        dir.mkdirs()
        ZipInputStream(tmp.inputStream().buffered()).use { zin ->
            var entry = zin.nextEntry
            while (entry != null) {
                val name = entry.name.substringAfterLast('/') // flat on purpose, so a zip can't write elsewhere
                if (!entry.isDirectory && name.isNotEmpty()) File(dir, name).outputStream().use { zin.copyTo(it) }
                entry = zin.nextEntry
            }
        }
        tmp.delete()
        val meta = File(dir, "meta.json")
        if (!meta.isFile) {
            dir.deleteRecursively()
            return@withContext "This zip has no meta.json, so Aether can't load it."
        }
        val lib = JSONObject(meta.readText()).optString("libraryName")
        if (lib.isBlank() || !File(dir, lib).isFile) {
            dir.deleteRecursively()
            return@withContext "The driver file named in meta.json is missing from the zip."
        }
        "Installed. In Aether open Settings > Renderer and choose it as the Vulkan driver."
    } catch (e: Exception) {
        "Couldn't install the driver: ${e.message}"
    }
}

@Composable
fun DriversScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<DriverItem>?>(null) }
    var gpu by remember { mutableStateOf<GpuInfo.Info?>(null) }
    var family by remember { mutableStateOf(7) }
    LaunchedEffect(Unit) {
        val g = withContext(Dispatchers.Default) { GpuInfo.detect() }
        gpu = g
        g.adrenoFamily?.let { family = it }
        items = fetchDrivers()
    }
    val g = gpu
    val shown = items?.filter { it.families.isEmpty() || family in it.families }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = onBack) { Text("Back") }
                Spacer(Modifier.width(12.dp))
                Text("Graphics drivers", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
        }
        item {
            GlassCard {
                Text("${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}", fontWeight = FontWeight.Bold)
                Text("Chip: ${SocInfo.model}", color = SynMuted)
                if (g == null) Text("Detecting your graphics chip...", color = SynMuted)
                else {
                    Text("GPU: ${g.renderer}", color = SynRed)
                    Text(adviceFor(g), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (g != null && g.kind == GpuInfo.Kind.ADRENO) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(6, 7, 8).forEach { f ->
                        FilterChip(
                            selected = family == f, onClick = { family = f },
                            label = { Text("Adreno ${f}xx") }, shape = RoundedCornerShape(50)
                        )
                    }
                }
            }
            when {
                shown == null -> item { Text("Loading the driver library...", color = SynMuted) }
                shown.isEmpty() -> item {
                    Text("No drivers found for this GPU right now. Check your connection and try again later.", color = SynMuted)
                }
                else -> items(shown) { d ->
                    DriverCard(d, family, onInstall = {
                        scope.launch {
                            Toast.makeText(ctx, "Installing...", Toast.LENGTH_SHORT).show()
                            Toast.makeText(ctx, installToAether(ctx, d), Toast.LENGTH_LONG).show()
                        }
                    })
                }
            }
            item {
                GlassCard {
                    Text("How to use", fontWeight = FontWeight.Bold)
                    val steps = if (hasAether) listOf(
                        "Tap Install to Aether on a driver.",
                        "Open Aether, then Settings > Renderer, and choose it as the Vulkan driver.",
                        "If a driver crashes or looks broken, pick another one."
                    ) else listOf(
                        "Tap Download on a driver. It saves to Downloads > Synapse-Turnip.",
                        "Open your emulator's settings and look for the GPU or custom driver option.",
                        "Import the zip, then restart the game. If it misbehaves, try another driver."
                    )
                    steps.forEachIndexed { i, step -> Text("${i + 1}.  $step", style = MaterialTheme.typography.bodyMedium) }
                    Text(
                        "These are community-made drivers in the AdrenoTools format. Use them at your own risk.",
                        color = SynMuted, style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun DriverCard(d: DriverItem, family: Int, onInstall: () -> Unit) {
    val ctx = LocalContext.current
    val matches = d.families.isEmpty() || family in d.families
    val designed = if (d.families.isEmpty()) "Compatibility not stated by the author"
    else "Designed for Adreno " + d.families.sorted().joinToString("/") { "${it}xx" }
    GlassCard {
        Text(d.file, fontWeight = FontWeight.Bold)
        Text(
            "${d.owner}  ·  ${d.date}  ·  ${"%.1f".format(d.sizeMb)} MB",
            color = SynMuted, style = MaterialTheme.typography.labelMedium
        )
        Text(designed, style = MaterialTheme.typography.bodyMedium)
        if (matches && d.families.isNotEmpty()) {
            Text("Fits your Adreno ${family}xx", color = SynYellow, fontWeight = FontWeight.SemiBold)
        }
        if (d.note.isNotEmpty()) Text(d.note, color = SynMuted, style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (hasAether) Button(onClick = onInstall) { Text("Install to Aether") }
            if (hasAether) OutlinedButton(onClick = { download(ctx, d) }) { Text("Download") }
            else Button(onClick = { download(ctx, d) }) { Text("Download") }
        }
    }
}

@Composable
fun DriversPromoCard() {
    val ctx = LocalContext.current
    Card(
        colors = CardDefaults.cardColors(containerColor = SynCard),
        border = BorderStroke(1.dp, SynGlassRim), shape = GxShape
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Turnip driver library", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Text(
                "Detects your phone's graphics chip and finds a matching driver if one exists.",
                color = SynMuted, style = MaterialTheme.typography.bodyMedium
            )
            Button(onClick = { ctx.startActivity(Intent(ctx, DriversActivity::class.java)) }) { Text("Open library") }
        }
    }
}
