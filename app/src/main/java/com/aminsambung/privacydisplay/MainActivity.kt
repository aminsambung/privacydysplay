package com.aminsambung.privacydisplay

import android.Manifest
import android.app.TimePickerDialog
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AppTheme {
                Surface(Modifier.fillMaxSize()) { HomeScreen() }
            }
        }
    }
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val ctx = LocalContext.current
    val scheme = if (Build.VERSION.SDK_INT >= 31) {
        if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
    } else if (dark) darkColorScheme() else lightColorScheme()
    MaterialTheme(colorScheme = scheme, content = content)
}

fun isA11yEnabled(ctx: Context): Boolean {
    val s = Settings.Secure.getString(
        ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false
    val cn = ComponentName(ctx, PrivacyAccessibilityService::class.java)
    return s.split(':').any {
        it.equals(cn.flattenToString(), true) || it.equals(cn.flattenToShortString(), true)
    }
}

fun fmtTime(m: Int) = "%02d:%02d".format(m / 60, m % 60)

@Composable
fun HomeScreen() {
    val ctx = LocalContext.current
    val p = remember { Prefs(ctx) }
    var tick by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }

    val overlayOk = remember(tick) { Settings.canDrawOverlays(ctx) }
    val a11yOk = remember(tick) { isA11yEnabled(ctx) }
    val notifAccessOk = remember(tick) {
        NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
    }
    val postOk = remember(tick) {
        Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
            ctx, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }
    val postLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }

    var protection by remember(tick) { mutableStateOf(p.protection) }
    var manual by remember(tick) { mutableStateOf(p.manualOn) }
    var mode by remember { mutableIntStateOf(p.mode) }
    var intensity by remember { mutableFloatStateOf(p.intensity.toFloat()) }
    var gap by remember { mutableFloatStateOf(p.patternGap.toFloat()) }
    var spotY by remember { mutableFloatStateOf(p.spotY.toFloat()) }
    var spotH by remember { mutableFloatStateOf(p.spotH.toFloat()) }
    var tilt by remember { mutableStateOf(p.tilt) }
    var tiltBoost by remember { mutableFloatStateOf(p.tiltBoost.toFloat()) }
    var sensitive by remember { mutableStateOf(p.sensitive) }
    var autoCount by remember { mutableIntStateOf(p.autoApps.size) }
    var schedule by remember { mutableStateOf(p.schedule) }
    var startMin by remember { mutableIntStateOf(p.startMin) }
    var endMin by remember { mutableIntStateOf(p.endMin) }
    var hideNotif by remember { mutableStateOf(p.hideNotif) }
    var hideAll by remember { mutableStateOf(p.hideAll) }
    var onlyActive by remember { mutableStateOf(p.notifOnlyActive) }
    var notifCount by remember { mutableIntStateOf(p.notifApps.size) }
    var picker by remember { mutableStateOf<String?>(null) }

    fun setProtection(on: Boolean) {
        if (on && !overlayOk && !a11yOk) {
            Toast.makeText(ctx, "Beri izin overlay atau aktifkan aksesibilitas dulu", Toast.LENGTH_LONG).show()
            return
        }
        p.protection = on
        protection = on
        if (on) PrivacyOverlayService.start(ctx) else PrivacyOverlayService.stop(ctx)
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Privacy Display", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Filter privasi layar versi software: redupkan, samarkan piksel, atau tampilkan hanya satu baris baca agar sulit diintip dari samping.",
            style = MaterialTheme.typography.bodyMedium
        )

        SectionCard("Kontrol utama") {
            SwitchRow("Proteksi aktif", "Menjalankan layanan & aturan otomatis", protection) { setProtection(it) }
            Button(
                onClick = {
                    manual = !manual
                    p.manualOn = manual
                    if (manual && !p.protection) {
                        setProtection(true)
                        if (!p.protection) {
                            manual = false
                            p.manualOn = false
                        }
                    }
                    PrivacyOverlayService.refresh()
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (manual) "Privasi layar: AKTIF (ketuk untuk matikan)" else "Privasi layar: MATI (ketuk untuk nyalakan)") }
            Text("Tip: tambahkan tile \"Privacy Display\" di panel Quick Settings.", style = MaterialTheme.typography.bodySmall)
        }

        SectionCard("Izin yang dibutuhkan") {
            PermRow("Tampil di atas aplikasi lain", overlayOk) {
                ctx.startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}"))
                )
            }
            PermRow("Aksesibilitas (auto per-aplikasi & kolom PIN)", a11yOk) {
                ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            PermRow("Akses notifikasi (samarkan isi notifikasi)", notifAccessOk) {
                ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
            PermRow("Izin posting notifikasi", postOk) {
                if (Build.VERSION.SDK_INT >= 33) postLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            Text(
                "Jika Aksesibilitas/Akses notifikasi abu-abu (APK di-sideload): Info aplikasi → menu ⋮ → Izinkan setelan terbatas.",
                style = MaterialTheme.typography.bodySmall
            )
        }

        SectionCard("Mode filter") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Redup", "Pola", "Baca").forEachIndexed { i, t ->
                    FilterChip(selected = mode == i, onClick = { mode = i; p.mode = i }, label = { Text(t) })
                }
            }
            Text(
                when (mode) {
                    1 -> "Pola piksel: garis halus + redup ringan, membuat teks kabur bila dilihat dari samping."
                    2 -> "Jendela baca: hanya satu pita layar yang terang, sisanya gelap."
                    else -> "Redup: lapisan gelap merata di seluruh layar."
                },
                style = MaterialTheme.typography.bodySmall
            )
            SliderRow("Intensitas", intensity, 10f..90f, "${intensity.toInt()}%") {
                intensity = it; p.intensity = it.toInt()
            }
            if (mode == 1) {
                SliderRow("Kerapatan pola (kecil = rapat)", gap, 2f..8f, "${gap.toInt()}") {
                    gap = it; p.patternGap = it.toInt()
                }
            }
            if (mode == 2) {
                SliderRow("Posisi jendela baca", spotY, 0f..80f, "${spotY.toInt()}%") {
                    spotY = it; p.spotY = it.toInt()
                }
                SliderRow("Tinggi jendela baca", spotH, 10f..50f, "${spotH.toInt()}%") {
                    spotH = it; p.spotH = it.toInt()
                }
            }
        }

        SectionCard("Anti-intip saat miring") {
            SwitchRow("Gelapkan saat ponsel dimiringkan", "Sensor gerak: makin miring ke samping, makin gelap", tilt) {
                tilt = it; p.tilt = it
            }
            if (tilt) {
                SliderRow("Tambahan gelap maksimum", tiltBoost, 10f..60f, "${tiltBoost.toInt()}%") {
                    tiltBoost = it; p.tiltBoost = it.toInt()
                }
            }
        }

        SectionCard("Perlindungan maksimum") {
            SwitchRow("Otomatis saat mengetik PIN/kata sandi", "Butuh aksesibilitas", sensitive) {
                sensitive = it; p.sensitive = it
            }
        }

        SectionCard("Aktif otomatis per aplikasi") {
            OutlinedButton(onClick = { picker = "auto" }, modifier = Modifier.fillMaxWidth()) {
                Text("Pilih aplikasi ($autoCount dipilih)")
            }
            Text("Butuh aksesibilitas. Filter menyala saat aplikasi terpilih dibuka.", style = MaterialTheme.typography.bodySmall)
        }

        SectionCard("Jadwal") {
            SwitchRow("Aktif sesuai jadwal", null, schedule) { schedule = it; p.schedule = it }
            if (schedule) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        TimePickerDialog(ctx, { _, h, m -> startMin = h * 60 + m; p.startMin = startMin }, startMin / 60, startMin % 60, true).show()
                    }) { Text("Mulai ${fmtTime(startMin)}") }
                    OutlinedButton(onClick = {
                        TimePickerDialog(ctx, { _, h, m -> endMin = h * 60 + m; p.endMin = endMin }, endMin / 60, endMin % 60, true).show()
                    }) { Text("Selesai ${fmtTime(endMin)}") }
                }
            }
        }

        SectionCard("Samarkan isi notifikasi") {
            SwitchRow("Sembunyikan isi notifikasi", "Notifikasi diganti versi tersamar; ketuk tetap membuka aplikasi", hideNotif) {
                hideNotif = it; p.hideNotif = it
            }
            if (hideNotif) {
                SwitchRow("Hanya saat privasi aktif", null, onlyActive) { onlyActive = it; p.notifOnlyActive = it }
                SwitchRow("Semua aplikasi", null, hideAll) { hideAll = it; p.hideAll = it }
                if (!hideAll) {
                    OutlinedButton(onClick = { picker = "notif" }, modifier = Modifier.fillMaxWidth()) {
                        Text("Pilih aplikasi ($notifCount dipilih)")
                    }
                }
            }
        }

        SectionCard("Catatan") {
            Text(
                "Privacy Display asli pada Galaxy S26 Ultra bekerja di level panel (hardware) dan menyempitkan sudut pandang secara fisik. " +
                    "Aplikasi ini hanya simulasi software: membantu, tetapi tidak sekuat panel hardware. " +
                    "Jika aksesibilitas tidak aktif, overlay dibatasi maksimal 80% gelap oleh Android 12+.",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }

    picker?.let { key ->
        AppPickerDialog(
            title = if (key == "auto") "Aplikasi auto-privasi" else "Aplikasi yang disamarkan",
            initial = if (key == "auto") p.autoApps else p.notifApps,
            onDismiss = { picker = null },
            onSave = { set ->
                if (key == "auto") {
                    p.autoApps = set; autoCount = set.size
                } else {
                    p.notifApps = set; notifCount = set.size
                }
                picker = null
            }
        )
    }
}

@Composable
fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
fun SwitchRow(label: String, sub: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, valueText: String, onChange: (Float) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(valueText, style = MaterialTheme.typography.bodyMedium)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
fun PermRow(label: String, ok: Boolean, onFix: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text((if (ok) "✓ " else "✗ ") + label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        if (!ok) TextButton(onClick = onFix) { Text("Atur") }
    }
}

@Composable
fun AppPickerDialog(title: String, initial: Set<String>, onDismiss: () -> Unit, onSave: (Set<String>) -> Unit) {
    val ctx = LocalContext.current
    var apps by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    var selected by remember { mutableStateOf(initial) }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.Default) {
            val pm = ctx.packageManager
            val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(i, 0)
                .map { it.loadLabel(pm).toString() to it.activityInfo.packageName }
                .filter { it.second != ctx.packageName }
                .distinctBy { it.second }
                .sortedBy { it.first.lowercase() }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    label = { Text("Cari") }, modifier = Modifier.fillMaxWidth()
                )
                val list = apps
                if (list == null) {
                    CircularProgressIndicator(Modifier.padding(16.dp))
                } else {
                    val filtered = list.filter { it.first.contains(query, true) }
                    LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        items(filtered, key = { it.second }) { (label, pkg) ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { selected = if (pkg in selected) selected - pkg else selected + pkg }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = pkg in selected, onCheckedChange = null)
                                Spacer(Modifier.width(8.dp))
                                Text(label)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(selected) }) { Text("Simpan") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}
