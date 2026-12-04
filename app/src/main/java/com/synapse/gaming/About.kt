package com.synapse.gaming

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

const val MOTTO = "Every game. Connected."

@Composable
fun AboutCard() {
    val ctx = LocalContext.current
    val version = try {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: ""
    } catch (e: Exception) {
        ""
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = SynCard),
        border = BorderStroke(1.dp, SynGlassRim), shape = GxShape
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GalaxyLogo(60.dp)
                Spacer(Modifier.width(14.dp))
                Column {
                    Text("Synapse Gaming", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text(MOTTO, color = SynYellow, fontWeight = FontWeight.SemiBold)
                    Text("Version $version", color = SynMuted, style = MaterialTheme.typography.labelMedium)
                }
            }
            Text(
                "Not affiliated with Sony, Microsoft, Nintendo, Sega, Valve or any other company. Bring your own games.",
                color = SynMuted, style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

// Where the chosen games folder lives on the phone, so it can be set once in an outside emulator
private fun gamesFolderPath(ctx: Context): String? {
    val saved = ctx.getSharedPreferences("synapse", Context.MODE_PRIVATE).getString("root", null) ?: return null
    return try {
        val id = DocumentsContract.getTreeDocumentId(Uri.parse(saved))
        val volume = id.substringBefore(':')
        val rest = id.substringAfter(':', "")
        val base = if (volume == "primary") "/storage/emulated/0" else "/storage/$volume"
        if (rest.isEmpty()) base else "$base/$rest"
    } catch (e: Exception) {
        null
    }
}

@Composable
fun Xbox360TipsCard() {
    val ctx = LocalContext.current
    val folder = gamesFolderPath(ctx)?.let { "$it/${Console.XBOX360.folderName}" }
    Card(
        colors = CardDefaults.cardColors(containerColor = SynCard),
        border = BorderStroke(1.dp, SynGlassRim), shape = GxShape
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Xbox 360 setup and speed tips", fontWeight = FontWeight.Bold)
            Text(
                "Xbox 360 games open in the aX360e app. Xbox 360 emulation on phones is still experimental.",
                color = SynMuted, style = MaterialTheme.typography.bodyMedium
            )
            if (folder != null) {
                Text("Games folder to use inside aX360e:", fontWeight = FontWeight.SemiBold)
                Text(folder, color = SynRed, style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = {
                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("folder", folder))
                    Toast.makeText(ctx, "Path copied", Toast.LENGTH_SHORT).show()
                }) { Text("Copy path") }
            }
            Text("Speed tips", fontWeight = FontWeight.SemiBold)
            listOf(
                "Use a Snapdragon 8-series phone. Adreno graphics work best.",
                "aX360e includes support for loading custom GPU drivers. Look for a driver option in its settings and try a custom Turnip driver.",
                "Lower the render resolution and turn off extras like anti-aliasing.",
                "Turn on your phone's Game or Performance mode, stay charged, keep it cool, and close other apps.",
                "Some games will stay slow whatever you change."
            ).forEach {
                Text("•  $it", style = MaterialTheme.typography.bodyMedium)
            }
            Text("Black screen or stuck menu?", fontWeight = FontWeight.SemiBold)
            listOf(
                "Try a different Turnip driver from the library. Graphics drivers are a common cause of black screens.",
                "Set the render resolution to the lowest option in aX360e.",
                "Update aX360e, since new versions fix game-specific problems.",
                "Test another game. If it works, the problem is that one game.",
                "Some games don't work in any Xbox 360 emulator yet."
            ).forEach {
                Text("•  $it", style = MaterialTheme.typography.bodyMedium)
            }
            OutlinedButton(onClick = {
                val pkg = emulatorPackage(ctx, Console.XBOX360)
                val launch = pkg?.let { ctx.packageManager.getLaunchIntentForPackage(it) }
                if (launch != null) ctx.startActivity(launch)
                else Toast.makeText(ctx, "No Xbox 360 emulator installed", Toast.LENGTH_SHORT).show()
            }) { Text("Open Xbox 360 emulator") }
            Button(onClick = { ctx.startActivity(Intent(ctx, DriversActivity::class.java)) }) { Text("Turnip driver library") }
        }
    }
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun TouchCard() {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("synapse", Context.MODE_PRIVATE) }
    var scale by remember { mutableFloatStateOf(prefs.getFloat("t_scale", 1f)) }
    var opacity by remember { mutableFloatStateOf(prefs.getFloat("t_opacity", 0.85f)) }
    var haptics by remember { mutableStateOf(prefs.getBoolean("t_haptics", true)) }
    var show by remember { mutableStateOf(prefs.getBoolean("t_show", true)) }
    Card(
        colors = CardDefaults.cardColors(containerColor = SynCard),
        border = BorderStroke(1.dp, SynGlassRim), shape = GxShape
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Touch controls", fontWeight = FontWeight.Bold)
            Text("For games that play inside Synapse.", color = SynMuted, style = MaterialTheme.typography.labelMedium)
            SwitchRow("Show on-screen controls", show) {
                show = it
                prefs.edit().putBoolean("t_show", it).apply()
            }
            Text("Button size: ${(scale * 100).toInt()}%")
            Slider(
                value = scale, onValueChange = { scale = it },
                onValueChangeFinished = { prefs.edit().putFloat("t_scale", scale).apply() },
                valueRange = 0.7f..1.4f
            )
            Text("Button opacity: ${(opacity * 100).toInt()}%")
            Slider(
                value = opacity, onValueChange = { opacity = it },
                onValueChangeFinished = { prefs.edit().putFloat("t_opacity", opacity).apply() },
                valueRange = 0.3f..1f
            )
            SwitchRow("Vibrate on press", haptics) {
                haptics = it
                prefs.edit().putBoolean("t_haptics", it).apply()
            }
        }
    }
}

@Composable
private fun ChoiceRow(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (value, label) ->
            FilterChip(
                selected = selected == value, onClick = { onSelect(value) }, label = { Text(label) },
                shape = androidx.compose.foundation.shape.RoundedCornerShape(50)
            )
        }
    }
}

@Composable
fun GraphicsCard() {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("synapse", Context.MODE_PRIVATE) }
    var filter by remember { mutableStateOf(prefs.getString("g_filter", "default") ?: "default") }
    var res by remember { mutableStateOf(prefs.getString("g_res", "2") ?: "2") }
    var tex by remember { mutableStateOf(prefs.getString("g_tex", "off") ?: "off") }
    Card(
        colors = CardDefaults.cardColors(containerColor = SynCard),
        border = BorderStroke(1.dp, SynGlassRim), shape = GxShape
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Graphics", fontWeight = FontWeight.Bold)
            Text(
                "For games that play inside Synapse. Applies the next time you start a game.",
                color = SynMuted, style = MaterialTheme.typography.labelMedium
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    Triple("Performance", "default" to "1", "off"),
                    Triple("Balanced", "sharp" to "2", "off"),
                    Triple("Maximum", "sharp" to "4", "4x")
                ).forEach { (label, fr, t) ->
                    OutlinedButton(onClick = {
                        filter = fr.first
                        res = fr.second
                        tex = t
                        prefs.edit().putString("g_filter", filter).putString("g_res", res).putString("g_tex", tex).apply()
                    }) { Text(label) }
                }
            }
            Text("Screen filter")
            ChoiceRow(
                listOf("default" to "Default", "sharp" to "Sharp", "crt" to "CRT", "lcd" to "LCD"), filter
            ) {
                filter = it
                prefs.edit().putString("g_filter", it).apply()
            }
            Text("Render resolution (PSP, N64)")
            ChoiceRow(listOf("1" to "1x", "2" to "2x", "3" to "3x", "4" to "4x"), res) {
                res = it
                prefs.edit().putString("g_res", it).apply()
            }
            Text("Texture upscaling (PSP)")
            ChoiceRow(listOf("off" to "Off", "2x" to "2x", "4x" to "4x"), tex) {
                tex = it
                prefs.edit().putString("g_tex", it).apply()
            }
            Text(
                "Higher settings look sharper but need a faster phone.",
                color = SynMuted, style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

@Composable
private fun ThemeSwatch(t: ThemePack, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(56.dp).clip(CircleShape)
                .background(Brush.linearGradient(listOf(t.primary, t.accent, t.accent2)))
                .border(
                    if (selected) 3.dp else 1.dp,
                    if (selected) Color.White else Color(0x33FFFFFF), CircleShape
                )
        )
        Spacer(Modifier.height(6.dp))
        Text(
            t.name, style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
fun ThemeCard() {
    val ctx = LocalContext.current
    Card(
        colors = CardDefaults.cardColors(containerColor = SynCard),
        border = BorderStroke(1.dp, SynGlassRim), shape = GxShape
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Color theme", fontWeight = FontWeight.Bold)
            Text(
                "Changes the app colors and the home screen icon.",
                color = SynMuted, style = MaterialTheme.typography.labelMedium
            )
            ThemePacks.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { t ->
                        ThemeSwatch(t, ThemeState.id == t.id, Modifier.weight(1f)) { ThemeState.set(ctx, t.id) }
                    }
                }
            }
            Text(
                "The icon can take a few seconds to change on your home screen.",
                color = SynMuted, style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
fun KeyboardCard() {
    Card(
        colors = CardDefaults.cardColors(containerColor = SynCard),
        border = BorderStroke(1.dp, SynGlassRim), shape = GxShape
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Keyboard controls", fontWeight = FontWeight.Bold)
            Text(
                "For BlueStacks, LDPlayer and other computer emulators. Works in games that play inside Synapse.",
                color = SynMuted, style = MaterialTheme.typography.labelMedium
            )
            listOf(
                "Arrow keys: D-pad",
                "I J K L: analog stick",
                "Z, X, A, S: bottom, right, left and top buttons",
                "Q and W: left and right shoulder buttons",
                "Enter: Start    Backspace or Right Shift: Select",
                "Mouse click: touch screen (DS and 3DS)"
            ).forEach { Text("•  $it", style = MaterialTheme.typography.bodyMedium) }
        }
    }
}
