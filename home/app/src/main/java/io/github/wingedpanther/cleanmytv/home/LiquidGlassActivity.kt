package io.github.wingedpanther.cleanmytv.home

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/**
 * Independent, deliberately minimal launcher based on CleanMyTV's app discovery and glyph extraction.
 * No recommendations, remote remapping, media access, or background services are started.
 */
class LiquidGlassActivity : ComponentActivity() {
    private val appsVersion = mutableIntStateOf(0)
    private val changed = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) { appsVersion.intValue++ }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { LiquidGlassScreen(appsVersion.intValue) }
        registerReceiver(changed, IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        })
    }

    override fun onResume() {
        super.onResume()
        appsVersion.intValue++
    }

    override fun onDestroy() {
        unregisterReceiver(changed)
        super.onDestroy()
    }
}

@Composable
private fun LiquidGlassScreen(version: Int) {
    val context = LocalContext.current
    var apps by remember { mutableStateOf(emptyList<TvApp>()) }
    var wallpaper by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(version) {
        // Original CleanMyTV algorithm; input tiles remain disabled by its default config.
        apps = loadApps(context, glyphs = true)
            .filter { it.pkg != context.packageName }
            .sortedBy { it.label.lowercase() }
        val f = ConfigStore.wallpaper(context)
        wallpaper = if (f.isFile) Wallpapers.screenPicture(context, f.path) else null
    }

    Box(
        modifier = Modifier.fillMaxSize().background(
            Brush.linearGradient(listOf(Color(0xFF75828E), Color(0xFF444E5B), Color(0xFF87939B)))
        )
    ) {
        // Frost the saved wallpaper, if the owner has supplied one. No wallpaper: soft slate gradient.
        wallpaper?.let {
            Image(
                bitmap = it,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().blur(34.dp)
            )
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF4F5968).copy(alpha = 0.52f),
                        Color(0xFF343F50).copy(alpha = 0.68f),
                        Color(0xFF64717E).copy(alpha = 0.52f)
                    )
                )
            )
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 146.dp),
            contentPadding = PaddingValues(horizontal = 72.dp, vertical = 72.dp),
            horizontalArrangement = Arrangement.spacedBy(22.dp),
            verticalArrangement = Arrangement.spacedBy(26.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(apps, key = { it.pkg }) { app ->
                GlassAppTile(app)
            }
        }
    }
}

@Composable
private fun GlassAppTile(app: TvApp) {
    val context = LocalContext.current
    var focused by remember { mutableStateOf(false) }
    val zoom by animateFloatAsState(
        targetValue = if (focused) 1.10f else 1f,
        label = "LiquidGlassFocus"
    )
    val corner = RoundedCornerShape(30.dp)
    val tint = Color(0xFFF3F7FB)
    Box(
        modifier = Modifier
            .size(126.dp)
            .scale(zoom)
            .clip(corner)
            .background(
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = if (focused) 0.36f else 0.20f),
                        Color(0xFFD7E8FA).copy(alpha = if (focused) 0.20f else 0.11f),
                        Color(0xFF8B9FB2).copy(alpha = 0.12f)
                    )
                )
            )
            .border(
                width = if (focused) 2.dp else 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = if (focused) 0.95f else 0.52f),
                        Color.White.copy(alpha = if (focused) 0.38f else 0.13f)
                    )
                ),
                shape = corner
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable {
                runCatching { context.startActivity(app.launch) }
            },
        contentAlignment = Alignment.Center
    ) {
        // CleanMyTV extracts the actual mark. No initials or app-name labels.
        val image = app.glyph?.let { it.mono ?: it.art } ?: app.art
        Image(
            bitmap = image,
            contentDescription = app.label, // accessibility only; never drawn on screen
            modifier = Modifier.size(68.dp),
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.tint(tint)
        )
    }
}
