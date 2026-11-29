package com.synapse.gaming

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class ThemePack(
    val id: String, val name: String,
    val primary: Color, val primaryLight: Color, val primaryDark: Color,
    val accent: Color, val accent2: Color, val bg: Color
)

val ThemePacks = listOf(
    ThemePack("cyber", "Cyber", Color(0xFFFCEE0A), Color(0xFFFFF66B), Color(0xFFD8CB00), Color(0xFF00F0FF), Color(0xFFFF2A6D), Color(0xFF0A0A0F)),
    ThemePack("violet", "Violet", Color(0xFFB26BFF), Color(0xFFD3A8FF), Color(0xFF8E45E8), Color(0xFF7DF9FF), Color(0xFFFF5FD2), Color(0xFF0B0714)),
    ThemePack("crimson", "Crimson", Color(0xFFFF3B4E), Color(0xFFFF7C89), Color(0xFFD61F33), Color(0xFFFFB347), Color(0xFFFF6B9D), Color(0xFF100809)),
    ThemePack("emerald", "Emerald", Color(0xFF2EF2A0), Color(0xFF8CFFCF), Color(0xFF12C77B), Color(0xFF00D4FF), Color(0xFFC6FF3D), Color(0xFF06100C)),
    ThemePack("ocean", "Ocean", Color(0xFF3EA8FF), Color(0xFF8CCBFF), Color(0xFF1E7FDB), Color(0xFF7CF4FF), Color(0xFF8B7CFF), Color(0xFF060B14)),
    ThemePack("sunset", "Sunset", Color(0xFFFF8A3D), Color(0xFFFFB27D), Color(0xFFE06A1B), Color(0xFFFFD166), Color(0xFFFF4D8D), Color(0xFF120A08))
)

// The chosen theme. Reading it inside Compose makes the whole app recolor when it changes.
object ThemeState {
    var id by mutableStateOf("cyber")
    val pack: ThemePack get() = ThemePacks.firstOrNull { it.id == id } ?: ThemePacks[0]

    fun load(ctx: Context) {
        id = ctx.getSharedPreferences("synapse", Context.MODE_PRIVATE).getString("theme", "cyber") ?: "cyber"
    }

    fun set(ctx: Context, newId: String) {
        id = newId
        ctx.getSharedPreferences("synapse", Context.MODE_PRIVATE).edit().putString("theme", newId).apply()
        applyIcon(ctx, newId)
    }
}

private fun aliasName(id: String) = "com.synapse.gaming.Icon" + id.replaceFirstChar { it.uppercase() }

// Switches the home screen icon by enabling the matching launcher alias
fun applyIcon(ctx: Context, id: String) {
    try {
        val pm = ctx.packageManager
        pm.setComponentEnabledSetting(
            ComponentName(ctx.packageName, aliasName(id)),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP
        )
        ThemePacks.filter { it.id != id }.forEach {
            pm.setComponentEnabledSetting(
                ComponentName(ctx.packageName, aliasName(it.id)),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP
            )
        }
    } catch (e: Exception) {
    }
}

// Names kept from earlier versions: they now follow the chosen theme
val SynBg: Color get() = ThemeState.pack.bg
val SynCard = Color(0x1AFFFFFF)       // frosted glass fill
val SynRed: Color get() = ThemeState.pack.accent     // accent text
val SynYellow: Color get() = ThemeState.pack.primary // main buttons
val SynPink: Color get() = ThemeState.pack.accent2
val SynBorder = Color(0x1FFFFFFF)    // hairline border
val SynText = Color(0xFFF4F6FA)
val SynMuted = Color(0xFF9AA3B5)
val GxShape = RoundedCornerShape(22.dp)
// Glass rim: bright at the top edge, fading down
val SynGlassRim = Brush.verticalGradient(listOf(Color(0x80FFFFFF), Color(0x14FFFFFF)))

private val BaseType = Typography()
private val ModernType = Typography(
    headlineSmall = BaseType.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
    titleLarge = BaseType.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = BaseType.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = BaseType.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    labelMedium = BaseType.labelMedium.copy(fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp)
)

@Composable
fun SynapseTheme(content: @Composable () -> Unit) {
    val p = ThemeState.pack
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = p.primary, onPrimary = Color(0xFF0A0A0F),
            secondary = p.accent, tertiary = p.accent2,
            background = p.bg, onBackground = SynText,
            surface = p.bg, onSurface = SynText,
            surfaceVariant = SynCard, onSurfaceVariant = SynMuted,
            secondaryContainer = lerp(p.bg, p.primary, 0.2f), onSecondaryContainer = p.primary,
            outline = Color(0xFF2A2F3D), outlineVariant = Color(0xFF1E2230)
        ),
        typography = ModernType
    ) {
        // Always light text, even outside a Surface
        CompositionLocalProvider(LocalContentColor provides SynText, content = content)
    }
}

// Accent color per console, used on game cards
val Console.color: Color get() = Color(tint)
