package id.ragantara

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import id.ragantara.ui.theme.RagantaraTheme
import java.text.DateFormat
import java.util.Date
import kotlin.math.cos

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { RagantaraTheme { Surface(Modifier.fillMaxSize()) { App() } } }
    }
}

@Composable
fun App() {
    val ctx = LocalContext.current
    val state by RecordingService.state.collectAsState()
    val live by RecordingService.points.collectAsState()
    var version by remember { mutableIntStateOf(0) }
    var denied by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    fun send(action: String) {
        val i = Intent(ctx, RecordingService::class.java).setAction(action)
        if (action == "start") ContextCompat.startForegroundService(ctx, i) else ctx.startService(i)
    }
    val ask = rememberLauncherForActivityResult(RequestMultiplePermissions()) {
        denied = ctx.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED
        if (!denied) send("start")
    }
    val unsaved = remember(version, state) { state == State.IDLE && Store.current(ctx.filesDir).exists() }

    Column(Modifier.safeDrawingPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("RAGANTARA", style = MaterialTheme.typography.headlineMedium)
        if (state != State.IDLE) {
            if (live.isEmpty()) Text(stringResource(R.string.waiting))
            if (state == State.PAUSED) Text(stringResource(R.string.paused))
            Numbers(stats(live))
            Route(live, Modifier.fillMaxWidth().weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton({ send(if (state == State.PAUSED) "resume" else "pause") }, Modifier.weight(1f).height(80.dp)) {
                    Text(stringResource(if (state == State.PAUSED) R.string.resume else R.string.pause))
                }
                Button({ send("stop") }, Modifier.weight(1f).height(80.dp)) { Text(stringResource(R.string.finish)) }
            }
        } else if (unsaved) {
            val pts = remember(version) { Store.read(Store.current(ctx.filesDir)) }
            Text(stringResource(R.string.unfinished))
            Numbers(stats(pts))
            Route(pts, Modifier.fillMaxWidth().weight(1f))
            Button({ Store.save(ctx.filesDir); version++ }, Modifier.fillMaxWidth().height(56.dp)) { Text(stringResource(R.string.save)) }
            TextButton({ confirm = true }) { Text(stringResource(R.string.discard)) }
        } else {
            val saved = remember(version) { Store.saved(ctx.filesDir).map { it.lastModified() to stats(Store.read(it)) } }
            if (saved.isEmpty()) Text(stringResource(R.string.empty))
            LazyColumn(Modifier.weight(1f)) {
                items(saved) { (date, s) ->
                    Text(DateFormat.getDateTimeInstance().format(Date(date)), Modifier.padding(top = 12.dp))
                    Numbers(s)
                    HorizontalDivider()
                }
            }
            if (BuildConfig.SUPABASE_URL.isNotEmpty()) Account()
            if (denied) Text(stringResource(R.string.need_gps), color = MaterialTheme.colorScheme.error)
            Button({
                val perms = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                if (Build.VERSION.SDK_INT >= 33) perms += Manifest.permission.POST_NOTIFICATIONS
                ask.launch(perms.toTypedArray())
            }, Modifier.fillMaxWidth().height(80.dp)) { Text(stringResource(R.string.start)) }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        text = { Text(stringResource(R.string.discard_ask)) },
        confirmButton = { TextButton({ Store.current(ctx.filesDir).delete(); confirm = false; version++ }) { Text(stringResource(R.string.discard)) } },
        dismissButton = { TextButton({ confirm = false }) { Text(stringResource(R.string.cancel)) } })
}

@Composable
fun Numbers(s: Stats) {
    val sec = s.movingMs / 1000
    val km = s.meters / 1000
    val pace = if (km < 0.05) "--" else (sec / km).toInt().let { "%d:%02d".format(it / 60, it % 60) }
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        listOf(R.string.distance to "%.2f".format(km),
            R.string.time to "%d:%02d:%02d".format(sec / 3600, sec / 60 % 60, sec % 60),
            R.string.pace to pace).forEach { (label, value) ->
            Column {
                Text(value, style = MaterialTheme.typography.headlineMedium)
                Text(stringResource(label), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

// Garis rute tanpa peta dasar; peta MapLibre menyusul.
@Composable
fun Route(points: List<Point>, modifier: Modifier) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(modifier) {
        if (points.size < 2) return@Canvas
        val k = cos(Math.toRadians(points[0].lat))
        val xs = points.map { it.lng * k }
        val ys = points.map { it.lat }
        val span = maxOf(xs.max() - xs.min(), ys.max() - ys.min(), 0.0005)
        val scale = minOf(size.width, size.height) * 0.9 / span
        fun at(i: Int) = Offset(
            (size.width / 2 + (xs[i] - (xs.min() + xs.max()) / 2) * scale).toFloat(),
            (size.height / 2 - (ys[i] - (ys.min() + ys.max()) / 2) * scale).toFloat())
        for (i in 1 until points.size)
            if (points[i].segment == points[i - 1].segment) drawLine(color, at(i - 1), at(i), 6.dp.toPx())
    }
}
