package com.synapse.gaming

import android.net.Uri
import android.os.Bundle
import android.content.Context
import android.view.HapticFeedbackConstants
import android.view.InputDevice
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.GLRetroViewData
import com.swordfish.libretrodroid.ShaderConfig
import com.swordfish.libretrodroid.Variable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream
import kotlin.math.roundToInt

class PlayerActivity : ComponentActivity() {
    var retro: GLRetroView? = null
    var canSave = false
    private var stickUp = false
    private var stickDown = false
    private var stickLeft = false
    private var stickRight = false
    private var saveKey = "game"

    private fun autosaveOn() = getSharedPreferences("synapse", MODE_PRIVATE).getBoolean("autosave", true)
    private fun stateFile() = File(File(filesDir, "autosave").apply { mkdirs() }, "$saveKey.state")

    // Saves the exact moment you are at, so the next launch resumes right there
    fun saveState() {
        val v = retro ?: return
        if (!canSave || !autosaveOn()) return
        try {
            val bytes = v.serializeState()
            if (bytes.isNotEmpty()) {
                val tmp = File(stateFile().path + ".tmp")
                tmp.writeBytes(bytes)
                tmp.renameTo(stateFile())
            }
        } catch (e: Exception) {
        }
    }

    fun restoreState() {
        val v = retro ?: return
        if (!autosaveOn()) return
        val f = stateFile()
        if (!f.exists()) return
        try {
            v.unserializeState(f.readBytes())
            Toast.makeText(this, "Resumed from your autosave", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
        }
    }

    override fun onPause() {
        saveState()
        super.onPause()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.setSustainedPerformanceMode(true)
        ThemeState.load(this)
        val uri = Uri.parse(intent.getStringExtra("uri"))
        saveKey = (intent.getStringExtra("uri") ?: "").hashCode().toString(16)
        val core = intent.getStringExtra("core")
        if (core == null) { finish(); return }
        val ext = intent.getStringExtra("ext") ?: ""
        setContent { SynapseTheme { PlayerScreen(uri, core, ext) } }
    }

    // Physical controllers go straight to the emulator
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val v = retro
        val fromPad = event.isFromSource(InputDevice.SOURCE_GAMEPAD) || event.isFromSource(InputDevice.SOURCE_JOYSTICK)
        if (v != null && fromPad && event.keyCode != KeyEvent.KEYCODE_BACK) {
            v.sendKeyEvent(event.action, event.keyCode)
            return true
        }
        // Computer keyboard (BlueStacks, LDPlayer, Chromebooks)
        if (v != null && !fromPad && event.repeatCount == 0) {
            val mapped = KEYBOARD_MAP[event.keyCode]
            if (mapped != null) {
                v.sendKeyEvent(event.action, mapped)
                return true
            }
            val down = event.action == KeyEvent.ACTION_DOWN
            when (event.keyCode) {
                KeyEvent.KEYCODE_I -> stickUp = down
                KeyEvent.KEYCODE_K -> stickDown = down
                KeyEvent.KEYCODE_J -> stickLeft = down
                KeyEvent.KEYCODE_L -> stickRight = down
                else -> return super.dispatchKeyEvent(event)
            }
            val x = (if (stickRight) 1f else 0f) - (if (stickLeft) 1f else 0f)
            val y = (if (stickDown) 1f else 0f) - (if (stickUp) 1f else 0f)
            v.sendMotionEvent(GLRetroView.MOTION_SOURCE_ANALOG_LEFT, x, y)
            return true
        }
        return super.dispatchKeyEvent(event)
    }
}

data class TouchPrefs(val scale: Float, val opacity: Float, val haptics: Boolean, val show: Boolean)

val LocalTouchPrefs = compositionLocalOf { TouchPrefs(1f, 0.85f, true, true) }

private fun readTouchPrefs(ctx: Context): TouchPrefs {
    val p = ctx.getSharedPreferences("synapse", Context.MODE_PRIVATE)
    return TouchPrefs(
        p.getFloat("t_scale", 1f), p.getFloat("t_opacity", 0.85f),
        p.getBoolean("t_haptics", true), p.getBoolean("t_show", true)
    )
}

// Screen filter chosen in Settings > Graphics
private fun shaderFor(ctx: Context): ShaderConfig =
    when (ctx.getSharedPreferences("synapse", Context.MODE_PRIVATE).getString("g_filter", "default")) {
        "sharp" -> ShaderConfig.Sharp
        "crt" -> ShaderConfig.CRT
        "lcd" -> ShaderConfig.LCD
        else -> ShaderConfig.Default
    }

// Core options for render resolution and texture upscaling
private fun coreVariables(core: String, ctx: Context): Array<Variable> {
    val p = ctx.getSharedPreferences("synapse", Context.MODE_PRIVATE)
    val res = p.getString("g_res", "2") ?: "2"
    val tex = p.getString("g_tex", "off") ?: "off"
    val list = mutableListOf<Variable>()
    when (core) {
        "ppsspp" -> {
            val size = mapOf("1" to "480x272", "2" to "960x544", "3" to "1440x816", "4" to "1920x1088")[res] ?: "960x544"
            list += Variable("ppsspp_internal_resolution", size)
            if (tex != "off") {
                list += Variable("ppsspp_texture_scaling_type", "xbrz")
                list += Variable("ppsspp_texture_scaling_level", tex)
            }
        }
        "mupen64plus_next_gles3" -> {
            val size = mapOf("1" to "320x240", "2" to "640x480", "3" to "960x720", "4" to "1280x960")[res] ?: "640x480"
            list += Variable("mupen64plus-43screensize", size)
        }
    }
    return list.toTypedArray()
}

// CPU type the app is running as (phones: arm64, BlueStacks / LDPlayer: x86_64)
fun coreAbi(ctx: Context): String {
    val dir = ctx.applicationInfo.nativeLibraryDir ?: ""
    return when {
        dir.endsWith("x86_64") -> "x86_64"
        dir.endsWith("x86") -> "x86"
        dir.endsWith("arm64") -> "arm64-v8a"
        dir.endsWith("arm") -> "armeabi-v7a"
        else -> "arm64-v8a"
    }
}

private val KEYBOARD_MAP = mapOf(
    KeyEvent.KEYCODE_DPAD_UP to KeyEvent.KEYCODE_DPAD_UP,
    KeyEvent.KEYCODE_DPAD_DOWN to KeyEvent.KEYCODE_DPAD_DOWN,
    KeyEvent.KEYCODE_DPAD_LEFT to KeyEvent.KEYCODE_DPAD_LEFT,
    KeyEvent.KEYCODE_DPAD_RIGHT to KeyEvent.KEYCODE_DPAD_RIGHT,
    KeyEvent.KEYCODE_Z to KeyEvent.KEYCODE_BUTTON_B,
    KeyEvent.KEYCODE_X to KeyEvent.KEYCODE_BUTTON_A,
    KeyEvent.KEYCODE_A to KeyEvent.KEYCODE_BUTTON_Y,
    KeyEvent.KEYCODE_S to KeyEvent.KEYCODE_BUTTON_X,
    KeyEvent.KEYCODE_Q to KeyEvent.KEYCODE_BUTTON_L1,
    KeyEvent.KEYCODE_W to KeyEvent.KEYCODE_BUTTON_R1,
    KeyEvent.KEYCODE_ENTER to KeyEvent.KEYCODE_BUTTON_START,
    KeyEvent.KEYCODE_DEL to KeyEvent.KEYCODE_BUTTON_SELECT,
    KeyEvent.KEYCODE_SHIFT_RIGHT to KeyEvent.KEYCODE_BUTTON_SELECT
)

// Extra files some cores need (fonts, system data), fetched once from the libretro server
private val CORE_ASSETS = mapOf("dolphin" to "Dolphin.zip", "ppsspp" to "PPSSPP.zip")

private fun ensureAssets(ctx: Context, core: String, say: (String) -> Unit) {
    val name = CORE_ASSETS[core] ?: return
    val sys = File(ctx.filesDir, "system").apply { mkdirs() }
    val marker = File(sys, ".assets_$core")
    if (marker.exists()) return
    say("Getting extra files (first time only)...")
    try {
        val conn = URL("https://buildbot.libretro.com/assets/system/$name").openConnection() as HttpURLConnection
        conn.connectTimeout = 10000
        conn.readTimeout = 30000
        ZipInputStream(conn.inputStream.buffered()).use { zip ->
            var e = zip.nextEntry
            while (e != null) {
                val out = File(sys, e.name)
                if (out.canonicalPath.startsWith(sys.canonicalPath + File.separator)) {
                    if (e.isDirectory) out.mkdirs()
                    else {
                        out.parentFile?.mkdirs()
                        out.outputStream().use { zip.copyTo(it) }
                    }
                }
                e = zip.nextEntry
            }
        }
        marker.createNewFile()
    } catch (e: Exception) {
        // the extras are optional, keep going without them
    }
}

private fun downloadCore(core: String, abi: String, out: File) {
    out.parentFile?.mkdirs()
    val tmp = File(out.path + ".tmp")
    val url = URL("https://buildbot.libretro.com/nightly/android/latest/$abi/${core}_libretro_android.so.zip")
    var found = false
    url.openStream().use { raw ->
        ZipInputStream(raw).use { zip ->
            var e = zip.nextEntry
            while (e != null && !found) {
                if (e.name.endsWith(".so")) {
                    tmp.outputStream().use { zip.copyTo(it) }
                    found = true
                } else e = zip.nextEntry
            }
        }
    }
    if (!found) { tmp.delete(); throw IllegalStateException("Core not found in download") }
    tmp.renameTo(out)
    out.setReadOnly() // Android 14 wants loaded code to be read-only
}

@Composable
fun PlayerScreen(uri: Uri, core: String, ext: String) {
    val act = LocalContext.current as PlayerActivity
    val fallbackPkg = act.intent.getStringExtra("fallbackPkg")
    var status by remember { mutableStateOf("Starting...") }
    var error by remember { mutableStateOf<String?>(null) }
    var paths by remember { mutableStateOf<Pair<String, String>?>(null) }
    var chosen by remember { mutableStateOf(core.substringBefore('|')) }

    LaunchedEffect(Unit) {
        try {
            paths = withContext(Dispatchers.IO) {
                val abi = coreAbi(act)
                var coreFile: File? = null
                var lastError: Exception? = null
                for (cand in core.split('|')) {
                    val f = File(
                        act.filesDir,
                        if (abi == "arm64-v8a") "cores/${cand}_libretro_android.so" else "cores/$abi/${cand}_libretro_android.so"
                    )
                    if (f.exists()) { coreFile = f; chosen = cand; break }
                    try {
                        status = "Downloading emulator (first time only)..."
                        downloadCore(cand, abi, f)
                        coreFile = f
                        chosen = cand
                        break
                    } catch (e: Exception) {
                        lastError = e
                    }
                }
                if (coreFile == null) throw (lastError ?: IllegalStateException("No emulator found for this console"))
                ensureAssets(act, chosen) { status = it }
                status = "Preparing game..."
                val dir = File(act.cacheDir, "games").apply { deleteRecursively(); mkdirs() }
                val game = File(dir, "game" + if (ext.isNotEmpty()) ".$ext" else "")
                act.contentResolver.openInputStream(uri)!!.use { i -> game.outputStream().use { i.copyTo(it) } }
                coreFile.path to game.path
            }
        } catch (e: Exception) {
            error = "Could not start: ${e.message}"
        }
    }

    // Resume from the autosave a moment after the game starts, then keep saving in the background
    LaunchedEffect(paths) {
        if (paths == null) return@LaunchedEffect
        delay(2200)
        act.restoreState()
        act.canSave = true
        if (chosen !in setOf("ppsspp", "dolphin", "play", "armsx2", "citra", "azahar")) {
            while (true) {
                delay(120_000)
                act.saveState()
            }
        }
    }

    val send: (Int, Int) -> Unit = { action, key -> act.retro?.sendKeyEvent(action, key) }
    val sendAxis: (Float, Float) -> Unit = { x, y ->
        act.retro?.sendMotionEvent(GLRetroView.MOTION_SOURCE_ANALOG_LEFT, x, y)
    }
    val psStyle = chosen == "ppsspp" || chosen == "pcsx_rearmed" || chosen == "play" || chosen == "armsx2"
    val showStick = psStyle || chosen in setOf("mupen64plus_next_gles3", "dolphin", "citra", "azahar")
    val tp = remember { readTouchPrefs(act) }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        val p = paths
        if (p != null) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { c ->
                    val data = GLRetroViewData(c).apply {
                        coreFilePath = p.first
                        gameFilePath = p.second
                        systemDirectory = File(c.filesDir, "system").apply { mkdirs() }.path
                        savesDirectory = File(c.filesDir, "saves").apply { mkdirs() }.path
                        shader = shaderFor(c)
                        variables = coreVariables(chosen, c)
                    }
                    GLRetroView(c, data).also {
                        act.retro = it
                        act.lifecycle.addObserver(it)
                    }
                }
            )
            // DS / 3DS: touching the screen taps the game's touch screen
            if (chosen == "melonds" || chosen == "citra" || chosen == "azahar") TouchScreenLayer(act)
            CompositionLocalProvider(LocalTouchPrefs provides tp) {
                if (tp.show) Controls(send, sendAxis, psStyle, showStick)
            }
        } else {
            Column(
                Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(error ?: status, color = Color.White)
                if (error != null) {
                    Spacer(Modifier.height(12.dp))
                    if (fallbackPkg != null) {
                        OutlinedButton(onClick = {
                            launchExternal(act, uri, fallbackPkg, "Emulator")
                            act.finish()
                        }) { Text("Open in emulator app") }
                        Spacer(Modifier.height(8.dp))
                    }
                    Button(onClick = { act.finish() }) { Text("Back") }
                }
            }
        }
    }
}

private val PadBg = Color(0x80303A46)

private fun Modifier.padPress(key: Int, send: (Int, Int) -> Unit, onDown: () -> Unit = {}): Modifier =
    pointerInput(key) {
        detectTapGestures(onPress = {
            onDown()
            send(KeyEvent.ACTION_DOWN, key)
            try { awaitRelease() } finally { send(KeyEvent.ACTION_UP, key) }
        })
    }

@Composable
private fun PadButton(
    label: String, key: Int, send: (Int, Int) -> Unit, size: Int = 52,
    textColor: Color = Color.White, textSize: Int = 16
) {
    val view = LocalView.current
    val tp = LocalTouchPrefs.current
    Box(
        Modifier.size(size.dp).background(PadBg, CircleShape).padPress(key, send) {
            if (tp.haptics) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        },
        contentAlignment = Alignment.Center
    ) { Text(label, color = textColor, fontSize = textSize.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun PillButton(label: String, key: Int, send: (Int, Int) -> Unit) {
    val view = LocalView.current
    val tp = LocalTouchPrefs.current
    Box(
        Modifier.width(76.dp).height(32.dp).background(PadBg, RoundedCornerShape(16.dp)).padPress(key, send) {
            if (tp.haptics) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        },
        contentAlignment = Alignment.Center
    ) { Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
}

// On-screen analog stick: drag the knob, values go to the emulator as -1..1
@Composable
private fun Stick(sendAxis: (Float, Float) -> Unit) {
    var thumb by remember { mutableStateOf(Offset.Zero) }
    Box(
        Modifier.size(112.dp).background(Color(0x40303A46), CircleShape)
            .pointerInput(Unit) {
                fun update(p: Offset) {
                    val r = size.width / 2f
                    val c = Offset(r, size.height / 2f)
                    var d = p - c
                    val dist = d.getDistance()
                    if (dist > r) d = d * (r / dist)
                    thumb = d
                    sendAxis(d.x / r, d.y / r)
                }
                detectDragGestures(
                    onDragStart = { update(it) },
                    onDrag = { change, _ -> update(change.position) },
                    onDragEnd = { thumb = Offset.Zero; sendAxis(0f, 0f) },
                    onDragCancel = { thumb = Offset.Zero; sendAxis(0f, 0f) }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.offset { IntOffset(thumb.x.roundToInt(), thumb.y.roundToInt()) }
                .size(52.dp).background(Color(0xB0ECE8E1), CircleShape)
        )
    }
}

@Composable
private fun BoxScope.Controls(
    send: (Int, Int) -> Unit, sendAxis: (Float, Float) -> Unit, psStyle: Boolean, showStick: Boolean
) {
    val tp = LocalTouchPrefs.current
    fun Modifier.cluster(origin: TransformOrigin) = graphicsLayer {
        scaleX = tp.scale
        scaleY = tp.scale
        transformOrigin = origin
        alpha = tp.opacity
    }
    // Left: D-pad (+ analog stick)
    Row(
        Modifier.align(Alignment.BottomStart).padding(20.dp).cluster(TransformOrigin(0f, 1f)),
        verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            PadButton("\u25B2", KeyEvent.KEYCODE_DPAD_UP, send)
            Row {
                PadButton("\u25C4", KeyEvent.KEYCODE_DPAD_LEFT, send)
                Spacer(Modifier.size(52.dp))
                PadButton("\u25BA", KeyEvent.KEYCODE_DPAD_RIGHT, send)
            }
            PadButton("\u25BC", KeyEvent.KEYCODE_DPAD_DOWN, send)
        }
        if (showStick) Stick(sendAxis)
    }

    // Right: face buttons
    Column(
        Modifier.align(Alignment.BottomEnd).padding(20.dp).cluster(TransformOrigin(1f, 1f)),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (psStyle) {
            // Triangle, Square, Circle, Cross (PlayStation layout)
            PadButton("\u25B3", KeyEvent.KEYCODE_BUTTON_X, send, textColor = Color(0xFF4CD08B), textSize = 24)
            Row {
                PadButton("\u25A1", KeyEvent.KEYCODE_BUTTON_Y, send, textColor = Color(0xFFE87BB0), textSize = 24)
                Spacer(Modifier.size(52.dp))
                PadButton("\u25CB", KeyEvent.KEYCODE_BUTTON_A, send, textColor = Color(0xFFFF5C5C), textSize = 24)
            }
            PadButton("\u2715", KeyEvent.KEYCODE_BUTTON_B, send, textColor = Color(0xFF6FA8FF), textSize = 24)
        } else {
            PadButton("X", KeyEvent.KEYCODE_BUTTON_X, send)
            Row {
                PadButton("Y", KeyEvent.KEYCODE_BUTTON_Y, send)
                Spacer(Modifier.size(52.dp))
                PadButton("A", KeyEvent.KEYCODE_BUTTON_A, send)
            }
            PadButton("B", KeyEvent.KEYCODE_BUTTON_B, send)
        }
    }

    // Shoulders
    Row(Modifier.align(Alignment.TopStart).padding(16.dp).cluster(TransformOrigin(0f, 0f))) { PadButton("L", KeyEvent.KEYCODE_BUTTON_L1, send, 48) }
    Row(Modifier.align(Alignment.TopEnd).padding(16.dp).cluster(TransformOrigin(1f, 0f))) { PadButton("R", KeyEvent.KEYCODE_BUTTON_R1, send, 48) }

    // Select / Start
    Row(
        Modifier.align(Alignment.TopCenter).padding(top = 20.dp).cluster(TransformOrigin(0.5f, 0f)),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PillButton("SELECT", KeyEvent.KEYCODE_BUTTON_SELECT, send)
        PillButton("START", KeyEvent.KEYCODE_BUTTON_START, send)
    }
}

// Sends touches on the screen to the emulator (for DS / 3DS touch screens)
@Composable
private fun TouchScreenLayer(act: PlayerActivity) {
    Box(
        Modifier.fillMaxSize().pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    val p = event.changes.firstOrNull() ?: continue
                    if (p.pressed) {
                        // 3 = pointer input
                        act.retro?.sendMotionEvent(
                            3,
                            (p.position.x / size.width).coerceIn(0f, 1f),
                            (p.position.y / size.height).coerceIn(0f, 1f)
                        )
                    } else {
                        act.retro?.sendMotionEvent(3, -1f, -1f)
                    }
                }
            }
        }
    )
}
