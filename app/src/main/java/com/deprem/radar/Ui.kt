package com.deprem.radar

import android.content.Context
import android.graphics.Color as AColor
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------- yardımcılar ----------

fun magColor(m: Double): Int = when {
    m < 3 -> AColor.rgb(76, 175, 80)
    m < 4 -> AColor.rgb(205, 190, 0)
    m < 5 -> AColor.rgb(255, 152, 0)
    m < 6 -> AColor.rgb(244, 67, 54)
    else -> AColor.rgb(136, 14, 79)
}

fun Double.f1(): String = String.format(Locale.US, "%.1f", this)

fun Quake.timeText(): String =
    SimpleDateFormat("d MMM HH:mm", Locale("tr", "TR")).format(Date(time))

fun Quake.agoText(): String {
    val min = (System.currentTimeMillis() - time) / 60_000
    return when {
        min < 1 -> "az önce"
        min < 60 -> "$min dk önce"
        min < 1440 -> "${min / 60} sa önce"
        else -> "${min / 1440} gün önce"
    }
}

private fun dot(ctx: Context, mag: Double, big: Boolean): Drawable {
    val d = ctx.resources.displayMetrics.density
    val base = (10 + mag * 3).coerceIn(12.0, 40.0) * (if (big) 1.5 else 1.0)
    val s = (base * d).toInt()
    return GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(magColor(mag))
        setStroke((2 * d).toInt(), if (big) AColor.BLACK else AColor.WHITE)
        setSize(s, s)
    }
}

// ---------- uygulama iskeleti ----------

@Composable
fun App(vm: QuakeViewModel) {
    var tab by remember { mutableIntStateOf(0) }
    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0, onClick = { tab = 0 },
                    icon = { Icon(Icons.Default.Place, null) },
                    label = { Text("Dünya Haritası") }
                )
                NavigationBarItem(
                    selected = tab == 1, onClick = { tab = 1 },
                    icon = { Icon(Icons.AutoMirrored.Filled.List, null) },
                    label = { Text("Türkiye") }
                )
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            if (tab == 0) MapScreen(vm) else TurkeyScreen(vm) { vm.select(it); tab = 0 }
        }
    }
}

// ---------- 1. ekran: dünya haritası ----------

@Composable
fun MapScreen(vm: QuakeViewModel) {
    val world by vm.world.collectAsState()
    val selected by vm.selected.collectAsState()
    val loading by vm.loading.collectAsState()
    val error by vm.error.collectAsState()

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            QuakeMap(world, selected, vm::select, Modifier.fillMaxSize())
            if (loading) {
                CircularProgressIndicator(
                    Modifier.align(Alignment.TopEnd).padding(12.dp).size(24.dp),
                    strokeWidth = 2.dp
                )
            }
            error?.let {
                Text(
                    it, color = Color.White, fontSize = 12.sp,
                    modifier = Modifier.align(Alignment.TopCenter).padding(8.dp)
                        .background(Color(0xCCB71C1C), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        selected?.let { DetailCard(it) }

        LazyRow(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(world.take(20), key = { it.id }) { q ->
                FilterChip(
                    selected = q.id == selected?.id,
                    onClick = { vm.select(q) },
                    label = { Text("M${q.mag.f1()} · ${q.place.take(22)}", maxLines = 1) }
                )
            }
        }
    }
}

@Composable
fun DetailCard(q: Quake) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(64.dp).clip(CircleShape).background(Color(magColor(q.mag))),
                contentAlignment = Alignment.Center
            ) {
                Text(q.mag.f1(), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(q.place, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                Text("Derinlik: ${q.depthKm.f1()} km (${q.depthClass})", fontSize = 13.sp)
                Text(
                    "Tahmini hissedilme alanı: ~${q.feltRadiusKm.toInt()} km yarıçap",
                    fontSize = 13.sp
                )
                Text(
                    "${q.timeText()} · ${q.agoText()} · ${q.source}",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun QuakeMap(
    quakes: List<Quake>,
    selected: Quake?,
    onSelect: (Quake) -> Unit,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val mapView = remember {
        MapView(ctx).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            minZoomLevel = 2.0
            controller.setZoom(3.0)
            controller.setCenter(GeoPoint(30.0, 20.0))
        }
    }
    DisposableEffect(Unit) {
        mapView.onResume()
        onDispose {
            mapView.onPause()
            mapView.onDetach()
        }
    }

    AndroidView(factory = { mapView }, modifier = modifier, update = { mv ->
        mv.overlays.clear()

        // seçili depremin tahmini etki alanı
        selected?.let { q ->
            val circle = Polygon(mv).apply {
                points = Polygon.pointsAsCircle(GeoPoint(q.lat, q.lon), q.feltRadiusKm * 1000)
                fillPaint.color = AColor.argb(45, 244, 67, 54)
                outlinePaint.color = AColor.argb(220, 244, 67, 54)
                outlinePaint.strokeWidth = 3f
            }
            mv.overlays.add(circle)
        }

        // tüm depremler (en büyük 200 + seçili)
        val shown = (quakes.sortedByDescending { it.mag }.take(200) + listOfNotNull(selected))
            .distinctBy { it.id }
        for (q in shown) {
            val isSel = q.id == selected?.id
            val m = Marker(mv).apply {
                position = GeoPoint(q.lat, q.lon)
                icon = dot(ctx, q.mag, isSel)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                relatedObject = q
                infoWindow = null
                setOnMarkerClickListener { marker, _ ->
                    (marker.relatedObject as? Quake)?.let(onSelect)
                    true
                }
            }
            mv.overlays.add(m)
        }

        // seçim değişince haritayı oraya kaydır
        if (selected != null && mv.tag != selected.id) {
            mv.tag = selected.id
            val r = selected.feltRadiusKm
            val zoom = when {
                r > 400 -> 4.5
                r > 150 -> 5.5
                r > 50 -> 6.5
                else -> 8.0
            }
            mv.controller.animateTo(GeoPoint(selected.lat, selected.lon), zoom, 800L)
        }
        mv.invalidate()
    })
}

// ---------- 2. ekran: Türkiye listesi ----------

@Composable
fun TurkeyScreen(vm: QuakeViewModel, onOpenOnMap: (Quake) -> Unit) {
    val turkey by vm.turkey.collectAsState()
    val loading by vm.loading.collectAsState()
    var minMag by remember { mutableDoubleStateOf(0.0) }
    val list = turkey.filter { it.mag >= minMag }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(0.0 to "Tümü", 3.0 to "3+", 4.0 to "4+", 5.0 to "5+").forEach { (v, label) ->
                FilterChip(selected = minMag == v, onClick = { minMag = v }, label = { Text(label) })
            }
            if (loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        }
        Text(
            "Kaynak: AFAD · son 7 gün · ${list.size} deprem",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 14.dp)
        )
        Spacer(Modifier.height(4.dp))
        LazyColumn(Modifier.fillMaxSize()) {
            items(list, key = { it.id }) { q ->
                Row(
                    Modifier.fillMaxWidth().clickable { onOpenOnMap(q) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(48.dp).clip(CircleShape).background(Color(magColor(q.mag))),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(q.mag.f1(), color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(q.place, fontWeight = FontWeight.Medium)
                        Text(
                            "Derinlik ${q.depthKm.f1()} km · ${q.timeText()} · ${q.agoText()}",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
