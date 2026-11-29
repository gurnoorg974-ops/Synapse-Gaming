package com.synapse.gaming

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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

@Composable
fun Xbox360TipsCard() {
    val ctx = LocalContext.current
    Card(
        colors = CardDefaults.cardColors(containerColor = SynCard),
        border = BorderStroke(1.dp, SynGlassRim), shape = GxShape
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Xbox 360 speed tips", fontWeight = FontWeight.Bold)
            Text(
                "Xbox 360 emulation on phones is still experimental. These help the most:",
                color = SynMuted, style = MaterialTheme.typography.bodyMedium
            )
            listOf(
                "Use a Snapdragon 8-series phone. Adreno graphics work best.",
                "In the emulator's settings, choose a custom Turnip graphics driver if it offers one.",
                "Lower the render resolution and turn off extras like anti-aliasing.",
                "Turn on your phone's Game or Performance mode, stay charged, keep it cool, and close other apps.",
                "Some games will stay slow whatever you change."
            ).forEach {
                Text("•  $it", style = MaterialTheme.typography.bodyMedium)
            }
            OutlinedButton(onClick = {
                val pkg = emulatorPackage(ctx, Console.XBOX360)
                val launch = pkg?.let { ctx.packageManager.getLaunchIntentForPackage(it) }
                if (launch != null) ctx.startActivity(launch)
                else Toast.makeText(ctx, "No Xbox 360 emulator installed", Toast.LENGTH_SHORT).show()
            }) { Text("Open Xbox 360 emulator") }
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
