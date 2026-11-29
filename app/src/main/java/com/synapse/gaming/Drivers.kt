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

private class Series(
    val id: String, val short: String, val name: String, val soc: String,
    val gpu: String, val family: Int, val socModels: List<String>
)

private val SeriesList = listOf(
    Series("s21", "S21", "Galaxy S21 series", "Snapdragon 888", "Adreno 660", 6, listOf("SM8350")),
    Series("s22", "S22", "Galaxy S22 series", "Snapdragon 8 Gen 1", "Adreno 730", 7, listOf("SM8450", "SM8475")),
    Series("s23", "S23", "Galaxy S23 series", "Snapdragon 8 Gen 2", "Adreno 740", 7, listOf("SM8550")),
    Series("s24", "S24", "Galaxy S24 series", "Snapdragon 8 Gen 3", "Adreno 750", 7, listOf("SM8650")),
    Series("s25", "S25", "Galaxy S25 series", "Snapdragon 8 Elite", "Adreno 830", 8, listOf("SM8750")),
    Series("s26", "S26", "Galaxy S26 series", "Snapdragon 8 Elite Gen 5", "Adreno 840", 8, listOf("SM8850"))
)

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

private fun detectSeries(): String {
    val soc = if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL.uppercase() else ""
    return SeriesList.firstOrNull { s -> s.socModels.any { it == soc } }?.id ?: "s24"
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

@Composable
fun DriversScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var items by remember { mutableStateOf<List<DriverItem>?>(null) }
    var selected by remember { mutableStateOf(detectSeries()) }
    LaunchedEffect(Unit) { items = fetchDrivers() }
    val series = SeriesList.first { it.id == selected }
    val shown = items?.filter { it.families.isEmpty() || series.family in it.families }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = onBack) { Text("Back") }
                Spacer(Modifier.width(12.dp))
                Text("Turnip drivers", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
        }
        item {
            Text(
                "Custom Turnip graphics drivers for aX360e. Pick your phone, then download the driver that fits it.",
                color = SynMuted
            )
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SeriesList.forEach { s ->
                    FilterChip(
                        selected = selected == s.id, onClick = { selected = s.id },
                        label = { Text(s.short) }, shape = RoundedCornerShape(50)
                    )
                }
            }
        }
        item {
            GlassCard {
                Text(series.name, fontWeight = FontWeight.Bold)
                Text("${series.soc}  ·  ${series.gpu}", color = SynRed)
                Text(
                    "Other phones with the same chip work too. Galaxy models with an Exynos chip can't use Turnip drivers.",
                    color = SynMuted, style = MaterialTheme.typography.labelMedium
                )
            }
        }
        when {
            shown == null -> item { Text("Loading the driver library...", color = SynMuted) }
            shown.isEmpty() -> item {
                Text("No drivers found for this phone right now. Check your connection and try again later.", color = SynMuted)
            }
            else -> items(shown) { d -> DriverCard(d, series) }
        }
        item {
            GlassCard {
                Text("How to use", fontWeight = FontWeight.Bold)
                listOf(
                    "Tap Download on a driver. It saves to Downloads > Synapse-Turnip.",
                    "Open aX360e and look in its settings for the GPU or custom driver option.",
                    "Import the zip from Downloads > Synapse-Turnip, then restart the game.",
                    "If a driver crashes or looks broken, try another one."
                ).forEachIndexed { i, step -> Text("${i + 1}.  $step", style = MaterialTheme.typography.bodyMedium) }
                Text(
                    "These are community-made drivers, so use them at your own risk. They are in the AdrenoTools format, " +
                        "which aX360e's driver loader should accept, but I can't confirm until you try.",
                    color = SynMuted, style = MaterialTheme.typography.labelMedium
                )
                OutlinedButton(onClick = {
                    val pkg = emulatorPackage(ctx, Console.XBOX360)
                    val launch = pkg?.let { ctx.packageManager.getLaunchIntentForPackage(it) }
                    if (launch != null) ctx.startActivity(launch)
                    else Toast.makeText(ctx, "No Xbox 360 emulator installed", Toast.LENGTH_SHORT).show()
                }) { Text("Open aX360e") }
            }
        }
    }
}

@Composable
private fun DriverCard(d: DriverItem, series: Series) {
    val ctx = LocalContext.current
    val matches = d.families.isEmpty() || series.family in d.families
    val designed = if (d.families.isEmpty()) "Compatibility not stated by the author"
    else "Designed for: " + SeriesList.filter { it.family in d.families }.joinToString(", ") { it.short } +
        " (Adreno " + d.families.sorted().joinToString("/") { "${it}xx" } + ")"
    GlassCard {
        Text(d.file, fontWeight = FontWeight.Bold)
        Text(
            "${d.owner}  ·  ${d.date}  ·  ${"%.1f".format(d.sizeMb)} MB",
            color = SynMuted, style = MaterialTheme.typography.labelMedium
        )
        Text(designed, style = MaterialTheme.typography.bodyMedium)
        if (matches && d.families.isNotEmpty()) {
            Text("Fits your ${series.short}", color = SynYellow, fontWeight = FontWeight.SemiBold)
        }
        if (d.note.isNotEmpty()) Text(d.note, color = SynMuted, style = MaterialTheme.typography.labelMedium)
        Button(onClick = { download(ctx, d) }) { Text("Download") }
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
                "Download custom Turnip graphics drivers for aX360e. Pick your Galaxy S-series phone and see which driver fits.",
                color = SynMuted, style = MaterialTheme.typography.bodyMedium
            )
            Button(onClick = { ctx.startActivity(Intent(ctx, DriversActivity::class.java)) }) { Text("Open library") }
        }
    }
}
