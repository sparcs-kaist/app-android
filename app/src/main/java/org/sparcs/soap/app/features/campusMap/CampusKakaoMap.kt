@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package org.sparcs.soap.app.features.campusMap

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import org.sparcs.soap.app.features.campusMap.components.poiColor
import org.sparcs.soap.app.features.campusMap.components.poiContentColor
import org.sparcs.soap.app.features.campusMap.components.icon
import com.kakao.vectormap.label.LabelTextBuilder
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kakao.vectormap.KakaoMap
import com.kakao.vectormap.KakaoMapReadyCallback
import com.kakao.vectormap.LatLng
import com.kakao.vectormap.MapLifeCycleCallback
import com.kakao.vectormap.MapView
import com.kakao.vectormap.MapType
import com.kakao.vectormap.camera.CameraAnimation
import com.kakao.vectormap.camera.CameraUpdateFactory
import com.kakao.vectormap.label.LabelOptions
import com.kakao.vectormap.label.LabelStyle
import com.kakao.vectormap.label.LabelStyles
import com.kakao.vectormap.label.LabelLayerOptions
import com.kakao.vectormap.route.RouteLineOptions
import com.kakao.vectormap.route.RouteLineSegment
import com.kakao.vectormap.route.RouteLineStyle
import kotlinx.coroutines.delay
import org.sparcs.soap.R
import org.sparcs.soap.app.shared.extensions.setSafeArea
import timber.log.Timber

private val campusCenter = LatLng.from(36.3701, 127.3618)

/** The host initializes KakaoMapSdk, just as MainActivity does. No user session is required. */
@Composable
fun CampusKakaoMap(viewport: CampusMapViewport, modifier: Modifier = Modifier) {
    var attempt by remember { mutableIntStateOf(0) }
    key(attempt) { CampusMapInstance(viewport, modifier, onRetry = { attempt++ }) }
}

@Composable
private fun CampusMapInstance(viewport: CampusMapViewport, modifier: Modifier, onRetry: () -> Unit) {
    val language = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val density = LocalDensity.current
    val onSelect by rememberUpdatedState(viewport.onPlaceSelected)
    val currentViewport by rememberUpdatedState(viewport)
    var map by remember { mutableStateOf<KakaoMap?>(null) }
    var failed by remember { mutableStateOf(false) }
    val mapView = remember(context) {
        try {
            MapView(context).apply { setFinishManually(true) }
        } catch (error: LinkageError) {
            Timber.w(error, "Campus map native renderer unavailable")
            null
        }
    }
    if (mapView == null) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.campus_map_error), modifier = Modifier.testTag("campus-map-error"))
        }
        return
    }
    val primary = MaterialTheme.colorScheme.primary.toArgb()
    val onPrimary = MaterialTheme.colorScheme.onPrimary.toArgb()
    val normal = MaterialTheme.colorScheme.surface.toArgb()
    val onNormal = MaterialTheme.colorScheme.onSurface.toArgb()
    val glyphs = CampusCategory.entries.associateWith { rememberVectorPainter(it.icon) }
    val markerCache = remember(primary, onPrimary, normal, onNormal, density.density) { mutableMapOf<String, Bitmap>() }

    DisposableEffect(mapView, lifecycle) {
        var disposed = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.resume()
                Lifecycle.Event.ON_PAUSE -> mapView.pause()
                else -> Unit
            }
        }
        try { mapView.start(object : MapLifeCycleCallback() {
            override fun onMapDestroy() = Unit
            override fun onMapError(error: Exception?) {
                mapView.post {
                    if (!disposed) {
                        map = null
                        failed = true
                        Timber.w(error, "Campus map could not be loaded")
                    }
                }
            }
        }, object : KakaoMapReadyCallback() {
            override fun getPosition(): LatLng = campusCenter
            override fun getZoomLevel(): Int = 16
            override fun onMapReady(readyMap: KakaoMap) {
                mapView.post {
                    if (!disposed) {
                        readyMap.setOnLabelClickListener { _, _, label ->
                            (label.tag as? String)?.let { id -> mapView.post { if (!disposed) onSelect(id) } }
                        }
                        readyMap.compass?.apply {
                            setBackToNorthOnClick(true)
                            hide()
                        }
                        readyMap.setOnCameraMoveEndListener { activeMap, position, _ ->
                            if (kotlin.math.abs(kotlin.math.sin(position.rotationAngle / 2)) > 0.01)
                                activeMap.compass?.show() else activeMap.compass?.hide()
                        }
                        map = readyMap
                    }
                }
            }
        }) } catch (error: Exception) { failed = true; Timber.w(error, "Campus map failed to start") }
        lifecycle.addObserver(observer)
        onDispose {
            disposed = true
            lifecycle.removeObserver(observer)
            mapView.pause()
            mapView.finish()
        }
    }

    LaunchedEffect(map, failed) {
        if (map == null && !failed) { delay(20_000); if (map == null) failed = true }
    }

    LaunchedEffect(map, language, viewport.places, viewport.selectedPlace?.id, viewport.origin, viewport.showOrigin, viewport.showAllPriorities, primary, onPrimary, normal, onNormal, density.density) {
        val layer = map?.labelManager?.layer ?: return@LaunchedEffect
        layer.removeAll()
        viewport.places.forEach { place ->
            val selected = place.id == viewport.selectedPlace?.id
            val bitmap = markerCache.getOrPut("place-${place.category}-$selected") {
                placeMarker(density, glyphs.getValue(place.category), place.category.poiColor.toArgb(), place.category.poiContentColor.toArgb(), selected)
            }
            val icon = LabelStyle.from(bitmap).setAnchorPoint(0.5f, 1f)
            val labeled = LabelStyle.from(bitmap).setAnchorPoint(0.5f, 1f)
                .setTextStyles((12 * density.density).toInt(), android.graphics.Color.rgb(42, 52, 60),
                    (2 * density.density).toInt(), android.graphics.Color.WHITE)
            val minZoom = if (viewport.showAllPriorities) 0 else when (place.priority) {
                0, 1 -> 0
                2 -> 16
                3 -> 17
                else -> 18
            }
            val styles = if (selected) LabelStyles.from(labeled)
                else if (minZoom >= 17) LabelStyles.from(labeled.setZoomLevel(minZoom))
                else LabelStyles.from(icon.setZoomLevel(minZoom), labeled.setZoomLevel(17))
            layer.addLabel(LabelOptions.from(place.id, LatLng.from(place.latitude, place.longitude))
                .setStyles(styles).setTexts(LabelTextBuilder().setTexts(if (selected) place.localizedName(language) else place.code ?: place.localizedName(language)))
                .setClickable(true).setTag(place.id).setRank(if (selected) 200L else 100L))
        }
        if (viewport.showOrigin) layer.addLabel(LabelOptions.from("campus-origin", LatLng.from(viewport.origin.latitude, viewport.origin.longitude))
            .setStyles(LabelStyles.from(LabelStyle.from(markerCache.getOrPut("origin") { originMarker(density.density, primary) }).setAnchorPoint(0.5f, 0.5f)))
            .setClickable(false).setRank(300L))
    }

    val busLayer = remember(map) { map?.labelManager?.addLayer(LabelLayerOptions.from("campus-buses")) }
    LaunchedEffect(busLayer, viewport.buses, primary, onPrimary) {
        busLayer?.removeAll()
        viewport.buses.forEachIndexed { index, coordinate ->
            val bitmap = markerCache.getOrPut("bus") { placeMarker(density, glyphs.getValue(CampusCategory.OlevStop), primary, onPrimary, false) }
            busLayer?.addLabel(LabelOptions.from("campus-bus-$index", LatLng.from(coordinate.latitude, coordinate.longitude))
                .setStyles(LabelStyles.from(LabelStyle.from(bitmap))).setClickable(false).setRank(400L))
        }
    }
    LaunchedEffect(map, viewport.route, primary, normal) {
        val layer = map?.routeLineManager?.layer ?: return@LaunchedEffect
        layer.removeAll()
        if (viewport.route.size >= 2) {
            layer.addRouteLine(RouteLineOptions.from(RouteLineSegment.from(viewport.route.map { LatLng.from(it.latitude, it.longitude) })
                .setStyles(RouteLineStyle.from(5f * density.density, primary, 2f * density.density, normal))))
        }
    }
    LaunchedEffect(map, viewport.satellite) {
        map?.apply {
            changeMapType(if (viewport.satellite) MapType.SKYVIEW else MapType.NORMAL)
            setPoiVisible(false)
        }
    }

    LaunchedEffect(map, viewport.topInset, viewport.bottomInset) {
        val margin = with(density) { 12.dp.roundToPx() }
        map?.compass?.setPosition(android.view.Gravity.TOP or android.view.Gravity.LEFT,
            margin.toFloat(), (viewport.topInset + margin).toFloat())
        map?.setSafeArea(margin, viewport.topInset + margin, margin, viewport.bottomInset + margin,
            margin, viewport.bottomInset + margin)
    }
    val walkPoints = viewport.route.takeIf { viewport.walking }
    var previousCamera by remember(map) { mutableStateOf<com.kakao.vectormap.camera.CameraPosition?>(null) }
    LaunchedEffect(map, viewport.selectedPlace?.id, viewport.places, viewport.topInset, viewport.bottomInset, walkPoints) {
        val readyMap = map ?: return@LaunchedEffect
        delay(200) // Wait for the sheet's new safe area before focusing the place.
        val selected = viewport.selectedPlace
        if (selected != null && previousCamera == null) previousCamera = readyMap.cameraPosition
        val restore = previousCamera.takeIf { selected == null }
        if (restore != null) previousCamera = null
        val update = if (restore != null) CameraUpdateFactory.newCameraPosition(restore) else if (!walkPoints.isNullOrEmpty()) {
            CameraUpdateFactory.fitMapPoints(walkPoints.map { LatLng.from(it.latitude, it.longitude) }.toTypedArray(),
                with(density) { 24.dp.roundToPx() }, 18)
        } else if (selected != null) {
            CameraUpdateFactory.newCenterPosition(LatLng.from(selected.latitude, selected.longitude), 18)
        } else if (viewport.places.isNotEmpty()) CameraUpdateFactory.fitMapPoints(
            viewport.places.map { LatLng.from(it.latitude, it.longitude) }.toTypedArray(), with(density) { 36.dp.roundToPx() }, 17)
        else CameraUpdateFactory.newCenterPosition(campusCenter, 16)
        readyMap.moveCamera(update, CameraAnimation.from(350))
    }
    LaunchedEffect(map, viewport.resetRequest) {
        if (viewport.resetRequest > 0) {
            delay(300)
            map?.moveCamera(CameraUpdateFactory.newCenterPosition(LatLng.from(currentViewport.origin.latitude, currentViewport.origin.longitude), 17),
                CameraAnimation.from(350))
        }
    }

    Box(modifier.fillMaxSize()) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize()
            .testTag(if (map != null) "campus-map-ready" else "campus-map-loading"))
        if (map == null) {
            Box(Modifier.fillMaxSize().padding(top = with(density) { viewport.topInset.toDp() },
                bottom = with(density) { viewport.bottomInset.toDp() }), contentAlignment = Alignment.Center) {
                Surface(shape = MaterialTheme.shapes.extraLarge, color = CardDefaults.cardColors().containerColor, shadowElevation = 4.dp) {
                    Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (failed) {
                            Text(stringResource(R.string.campus_map_error), modifier = Modifier.testTag("campus-map-error"))
                            FilledTonalButton(onClick = onRetry, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.campus_retry)) }
                        } else {
                            LoadingIndicator(Modifier.size(40.dp))
                            Spacer(Modifier.height(8.dp))
                            Text(stringResource(R.string.campus_loading), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
        if (map != null) CampusZoomControls(
            onZoomIn = { map?.moveCamera(CameraUpdateFactory.zoomIn()) },
            onZoomOut = { map?.moveCamera(CameraUpdateFactory.zoomOut()) },
            modifier = Modifier.align(Alignment.TopEnd)
                // Below the layers button the screen places at this corner.
                .padding(top = with(density) { viewport.topInset.toDp() } + 64.dp, end = 12.dp),
        )
    }
}

@Composable
internal fun CampusZoomControls(onZoomIn: () -> Unit, onZoomOut: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        FilledTonalIconButton(onClick = onZoomIn, modifier = Modifier.size(48.dp),
            shapes = IconButtonDefaults.shapes(shape = RoundedCornerShape(24.dp, 24.dp, 4.dp, 4.dp))) {
            Icon(Icons.Rounded.Add, stringResource(R.string.campus_zoom_in), Modifier.size(20.dp))
        }
        FilledTonalIconButton(onClick = onZoomOut, modifier = Modifier.size(48.dp),
            shapes = IconButtonDefaults.shapes(shape = RoundedCornerShape(4.dp, 4.dp, 24.dp, 24.dp))) {
            Icon(Icons.Rounded.Remove, stringResource(R.string.campus_zoom_out), Modifier.size(20.dp))
        }
    }
}

private fun originMarker(density: Float, color: Int): Bitmap {
    val size = kotlin.math.ceil(28f * density).toInt()
    return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { bitmap ->
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        val center = size / 2f
        paint.alpha = 40
        canvas.drawCircle(center, center, center, paint)
        paint.color = android.graphics.Color.WHITE
        canvas.drawCircle(center, center, 8f * density, paint)
        paint.color = color
        canvas.drawCircle(center, center, 5.75f * density, paint)
    }
}

private fun placeMarker(density: Density, glyph: Painter, fill: Int, ink: Int, selected: Boolean): Bitmap {
    val width = if (selected) 31f else 23f
    val height = width * 1.16f
    val pixels = density.density
    val bitmap = Bitmap.createBitmap(kotlin.math.ceil(width * pixels).toInt(),
        kotlin.math.ceil(height * pixels).toInt(), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.save()
    canvas.scale(width * pixels / 24f, height * pixels / 28f)
    val pin = Path().apply {
        moveTo(12f, 27f)
        cubicTo(10.6f, 27f, 1.1f, 19f, 1.1f, 12f)
        cubicTo(1.1f, -2.5f, 22.9f, -2.5f, 22.9f, 12f)
        cubicTo(22.9f, 19f, 13.4f, 27f, 12f, 27f)
        close()
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fill }
    canvas.drawPath(pin, paint)
    paint.apply { style = Paint.Style.STROKE; color = android.graphics.Color.WHITE; strokeWidth = 1.5f }
    canvas.drawPath(pin, paint)
    canvas.restore()

    val iconSize = width * pixels * 0.55f
    CanvasDrawScope().draw(density, LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(bitmap.asImageBitmap()),
        Size(bitmap.width.toFloat(), bitmap.height.toFloat())) {
        translate((size.width - iconSize) / 2, width * pixels * 0.49f - iconSize / 2) {
            with(glyph) { draw(Size(iconSize, iconSize), colorFilter = ColorFilter.tint(Color(ink))) }
        }
    }
    return bitmap
}
