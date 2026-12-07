package com.suptek.overlayfx

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    private var granted by mutableStateOf(false)

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        if (Build.VERSION.SDK_INT >= 33)
            registerForActivityResult(ActivityResultContracts.RequestPermission()) {}.launch(Manifest.permission.POST_NOTIFICATIONS)
        setContent { MaterialTheme(colorScheme = darkColorScheme()) { Surface(Modifier.fillMaxSize()) { Screen() } } }
    }

    override fun onResume() {
        super.onResume()
        granted = Settings.canDrawOverlays(this)
        if (granted) startForegroundService(Intent(this, FxService::class.java))
    }

    fun test(e: String) { startForegroundService(Intent(this, FxService::class.java).putExtra("test", e)) }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun Screen() {
        val sp = Cfg.sp(this)
        var px by remember { mutableFloatStateOf(sp.getFloat("x", .5f)) }
        var py by remember { mutableFloatStateOf(sp.getFloat("y", .5f)) }
        var bs by remember { mutableStateOf(IntSize.Zero) }
        var sz by remember { mutableFloatStateOf(sp.getFloat("size", 1f)) }
        var du by remember { mutableFloatStateOf(sp.getFloat("dur", 2.2f)) }
        fun pos(x: Float, y: Float) {
            px = (x / bs.width).coerceIn(0f, 1f); py = (y / bs.height).coerceIn(0f, 1f)
            sp.edit().putFloat("x", px).putFloat("y", py).apply()
        }
        Column(Modifier.systemBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp)) {
            Text("OverlayFx", style = MaterialTheme.typography.headlineMedium)
            if (!granted) {
                Text("Нужно разрешение «Поверх других окон»", Modifier.padding(vertical = 8.dp))
                Button({ startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) }) { Text("Выдать разрешение") }
            } else Text("Работает в фоне ✓", Modifier.padding(vertical = 8.dp))

            Text("Где появляется анимация — тапни или води пальцем")
            Box(
                Modifier.padding(vertical = 8.dp).width(170.dp).aspectRatio(9f / 19.5f)
                    .clip(RoundedCornerShape(22.dp)).background(Color(0xFF2A2A2E))
                    .onSizeChanged { bs = it }
                    .pointerInput(Unit) { detectTapGestures { pos(it.x, it.y) } }
                    .pointerInput(Unit) { detectDragGestures { ch, _ -> pos(ch.position.x, ch.position.y) } }
            ) {
                Box(Modifier.offset { IntOffset((px * bs.width - 10.dp.toPx()).toInt(), (py * bs.height - 10.dp.toPx()).toInt()) }
                    .size(20.dp).background(Color.Cyan, CircleShape))
            }

            Text("Размер: ${"%.1f".format(sz)}×")
            Slider(sz, { sz = it; sp.edit().putFloat("size", it).apply() }, valueRange = .5f..2.5f)
            Text("Длительность: ${"%.1f".format(du)} с")
            Slider(du, { du = it; sp.edit().putFloat("dur", it).apply() }, valueRange = 1f..6f)

            Cfg.EVENTS.forEach { (e, name) ->
                var on by remember { mutableStateOf(sp.getBoolean("on_$e", true)) }
                var fx by remember { mutableIntStateOf(sp.getInt("fx_$e", Cfg.FX0[e]!!)) }
                var hue by remember { mutableFloatStateOf(sp.getFloat("hue_$e", Cfg.HUE[e]!!)) }
                Card(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                            Button({ test(e) }) { Text("Тест") }
                            Spacer(Modifier.width(8.dp))
                            Switch(on, { on = it; sp.edit().putBoolean("on_$e", it).apply() })
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState())) {
                            Cfg.FX.forEachIndexed { i, n ->
                                FilterChip(fx == i, { fx = i; sp.edit().putInt("fx_$e", i).apply() }, { Text(n) }, Modifier.padding(end = 6.dp))
                            }
                        }
                        Text("Цвет")
                        Slider(hue, { hue = it; sp.edit().putFloat("hue_$e", it).apply() }, valueRange = 0f..360f)
                    }
                }
            }
        }
    }
}
