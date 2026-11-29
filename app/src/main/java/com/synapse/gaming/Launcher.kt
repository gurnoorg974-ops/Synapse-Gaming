package com.synapse.gaming

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

fun launchGame(ctx: Context, game: Game) {
    val builtIn = game.console.core
    val exp = if (builtIn == null && isExperimental(ctx, game.console)) game.console.expCore else null
    val core = builtIn ?: exp
    if (core != null) {
        ctx.startActivity(
            Intent(ctx, PlayerActivity::class.java)
                .putExtra("uri", game.uri.toString())
                .putExtra("core", core)
                .putExtra("ext", game.ext)
                .putExtra("title", game.title)
                .putExtra("fallbackPkg", if (exp != null) emulatorPackage(ctx, game.console) else null)
        )
        return
    }
    val pkg = emulatorPackage(ctx, game.console) ?: game.console.emuPackage
    launchExternal(ctx, game.uri, pkg, "${game.console.label} emulator", game.title)
}

// Opens a game in an outside emulator app (or just opens the app)
fun launchExternal(ctx: Context, uri: Uri, pkg: String, label: String, gameTitle: String? = null) {
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setPackage(pkg)
        setDataAndType(uri, "*/*")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        ctx.startActivity(intent)
    } catch (e: Exception) {
        val fallback = ctx.packageManager.getLaunchIntentForPackage(pkg)
        if (fallback != null) {
            ctx.startActivity(fallback)
            if (gameTitle != null) {
                Toast.makeText(ctx, "Opened $label. Pick \"$gameTitle\" inside it.", Toast.LENGTH_LONG).show()
            }
        }
        else Toast.makeText(ctx, "$label not installed", Toast.LENGTH_LONG).show()
    }
}

// Returns the installed emulator app for a console (by package name, or by app name)
fun emulatorPackage(ctx: Context, c: Console): String? {
    val pm = ctx.packageManager
    listOfNotNull(c.emuPackage.ifEmpty { null }, c.altPackage)
        .firstOrNull { pm.getLaunchIntentForPackage(it) != null }?.let { return it }
    val words = when (c) {
        Console.XBOX360 -> listOf("ax360e", "x360 mobile")
        else -> emptyList()
    }
    if (words.isEmpty()) return null
    val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(main, 0).firstOrNull { ri ->
        val label = ri.loadLabel(pm).toString().lowercase()
        words.any { it in label }
    }?.activityInfo?.packageName
}
