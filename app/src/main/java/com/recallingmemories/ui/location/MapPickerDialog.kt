package com.recallingmemories.ui.location

import android.content.ComponentCallbacks2
import android.content.res.Configuration
import android.os.Bundle
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.amap.api.maps.AMap
import com.amap.api.maps.CameraUpdateFactory
import com.amap.api.maps.TextureMapView
import com.amap.api.maps.model.LatLng
import com.amap.api.maps.model.Marker
import com.amap.api.maps.model.MarkerOptions
import com.recallingmemories.service.LocationService
import com.recallingmemories.service.PrivacyConsentManager
import com.recallingmemories.ui.theme.AppRadius
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 全屏地图选点页（以 Dialog 覆盖当前编辑页，避免丢失记录页/详情编辑态未保存内容）。
 *
 * 点击地图落点后先用系统 Geocoder 反查地址名称，失败或超时回退为坐标文案；
 * 未同意隐私说明前不初始化高德地图/定位 SDK。
 */
@Composable
fun MapPickerDialog(
    initialLatitude: Double? = null,
    initialLongitude: Double? = null,
    initialName: String? = null,
    onDismiss: () -> Unit,
    onPicked: (PickedLocation) -> Unit
) {
    val context = LocalContext.current
    var privacyAccepted by remember { mutableStateOf(PrivacyConsentManager.isAccepted(context)) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                if (!privacyAccepted) {
                    MapPickerPrivacyGate(
                        onDismiss = onDismiss,
                        onAccept = {
                            if (PrivacyConsentManager.accept(context)) {
                                privacyAccepted = true
                            } else {
                                Toast.makeText(context, "启用失败，请稍后重试", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                } else {
                    MapPickerContent(
                        initialLatitude = initialLatitude,
                        initialLongitude = initialLongitude,
                        initialName = initialName,
                        onDismiss = onDismiss,
                        onPicked = onPicked
                    )
                }
            }
        }
    }
}

@Composable
private fun MapPickerPrivacyGate(
    onDismiss: () -> Unit,
    onAccept: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.LocationOn,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "地图选点需要高德 SDK",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "您此前选择了仅使用本地功能。启用地图选点前，需同意高德地图/定位 SDK 按隐私协议处理设备信息、网络信息与位置信息。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onAccept,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(AppRadius.chip)
        ) {
            Text("同意并启用地图选点")
        }
        Spacer(modifier = Modifier.height(6.dp))
        TextButton(onClick = onDismiss) {
            Text("取消")
        }
    }
}

@Composable
private fun MapPickerContent(
    initialLatitude: Double?,
    initialLongitude: Double?,
    initialName: String?,
    onDismiss: () -> Unit,
    onPicked: (PickedLocation) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val locationService = remember { LocationService(context.applicationContext) }
    val scope = rememberCoroutineScope()

    var selectedLatLng by remember { mutableStateOf<LatLng?>(null) }
    val hasInitialCoordinate = initialLatitude != null && initialLongitude != null &&
        initialLatitude in -90.0..90.0 && initialLongitude in -180.0..180.0
    var resolvedName by remember {
        mutableStateOf(
            if (hasInitialCoordinate) initialName?.trim()?.takeIf { it.isNotBlank() } else null
        )
    }
    var isResolving by remember { mutableStateOf(false) }
    var isLocating by remember { mutableStateOf(false) }
    var mapRef by remember { mutableStateOf<AMap?>(null) }
    var markerRef by remember { mutableStateOf<Marker?>(null) }
    var initialCameraApplied by remember { mutableStateOf(false) }
    var hasLocationPermission by remember { mutableStateOf(context.hasAnyLocationPermission()) }
    var resolveJob by remember { mutableStateOf<Job?>(null) }

    fun resolveAddress(latLng: LatLng) {
        resolveJob?.cancel()
        resolvedName = null
        isResolving = true
        resolveJob = scope.launch {
            val address = try {
                withTimeoutOrNull(5_000L) {
                    locationService.reverseGeocode(latLng.latitude, latLng.longitude)
                }?.trim()?.takeIf { it.isNotBlank() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            isResolving = false
            resolvedName = address ?: formatCoordinates(latLng.latitude, latLng.longitude)
        }
    }

    fun selectPoint(latLng: LatLng, moveCamera: Boolean, preResolvedName: String? = null) {
        selectedLatLng = latLng
        markerRef?.remove()
        markerRef = mapRef?.addMarker(MarkerOptions().position(latLng))
        if (moveCamera) {
            mapRef?.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, 16f))
        }
        val preset = preResolvedName?.trim()?.takeIf { it.isNotBlank() }
        if (preset != null) {
            resolveJob?.cancel()
            isResolving = false
            resolvedName = preset
        } else {
            resolveAddress(latLng)
        }
    }

    fun locateHere() {
        if (isLocating) return
        isLocating = true
        scope.launch {
            val location = try {
                locationService.requestCurrentLocation()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            isLocating = false
            if (location != null) {
                selectPoint(
                    latLng = LatLng(location.latitude, location.longitude),
                    moveCamera = true,
                    preResolvedName = location.name
                )
            } else {
                Toast.makeText(context, "未获取到当前位置，可直接点击地图选点", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val permissionLauncher = rememberLocationPermissionLauncher(
        onGranted = {
            hasLocationPermission = true
            locateHere()
        },
        onDenied = {
            Toast.makeText(context, "未获得定位权限，可直接点击地图选点", Toast.LENGTH_SHORT).show()
        }
    )

    val mapView = remember(lifecycleOwner) { TextureMapView(context) }
    DisposableEffect(mapView, lifecycleOwner) {
        var destroyed = false
        fun destroyOnce() {
            if (!destroyed) {
                destroyed = true
                runCatching { mapView.onDestroy() }
            }
        }
        mapView.onCreate(Bundle())
        // 弹窗在 Activity 已处于 RESUMED 时打开，不会收到后续 ON_RESUME，这里主动恢复一次。
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            runCatching { mapView.onResume() }
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> runCatching { mapView.onResume() }
                Lifecycle.Event.ON_PAUSE -> {
                    runCatching { mapView.onSaveInstanceState(Bundle()) }
                    runCatching { mapView.onPause() }
                }
                Lifecycle.Event.ON_DESTROY -> destroyOnce()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        val componentCallbacks = object : ComponentCallbacks2 {
            override fun onConfigurationChanged(newConfig: Configuration) {}
            override fun onLowMemory() {
                runCatching { mapView.onLowMemory() }
            }

            override fun onTrimMemory(level: Int) {
                runCatching { mapView.onLowMemory() }
            }
        }
        context.applicationContext.registerComponentCallbacks(componentCallbacks)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            context.applicationContext.unregisterComponentCallbacks(componentCallbacks)
            runCatching { mapView.onSaveInstanceState(Bundle()) }
            destroyOnce()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onDismiss) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text(
                text = "地图选点",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { mapView },
                update = { view ->
                    val aMap = view.map
                    mapRef = aMap
                    aMap.uiSettings.apply {
                        isZoomControlsEnabled = true
                        isMyLocationButtonEnabled = false
                        isCompassEnabled = true
                    }
                    aMap.isMyLocationEnabled = hasLocationPermission
                    aMap.setOnMapClickListener { latLng ->
                        selectPoint(latLng, moveCamera = false)
                    }
                    if (!initialCameraApplied) {
                        initialCameraApplied = true
                        val startLat = initialLatitude
                        val startLon = initialLongitude
                        if (startLat != null && startLon != null &&
                            startLat in -90.0..90.0 && startLon in -180.0..180.0
                        ) {
                            val start = LatLng(startLat, startLon)
                            aMap.moveCamera(CameraUpdateFactory.newLatLngZoom(start, 15f))
                            selectPoint(start, moveCamera = false, preResolvedName = initialName)
                        } else {
                            aMap.moveCamera(
                                CameraUpdateFactory.newLatLngZoom(LatLng(35.8617, 104.1954), 4f)
                            )
                        }
                    }
                }
            )

            SmallFloatingActionButton(
                onClick = {
                    if (!hasLocationPermission) {
                        permissionLauncher.launch(LOCATION_PERMISSIONS)
                    } else {
                        locateHere()
                    }
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp),
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                if (isLocating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Icon(Icons.Default.MyLocation, contentDescription = "回到我的位置")
                }
            }

            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(12.dp),
                shape = RoundedCornerShape(AppRadius.card),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 6.dp
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    val point = selectedLatLng
                    val name = resolvedName
                    if (point == null) {
                        Text(
                            text = "点击地图选择位置",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "落点后会自动反查地址；也可点右上角回到当前位置",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when {
                                    isResolving -> "正在查找地点…"
                                    !name.isNullOrBlank() -> name
                                    else -> formatCoordinates(point.latitude, point.longitude)
                                },
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (isResolving) {
                                Spacer(modifier = Modifier.width(8.dp))
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "坐标 ${formatCoordinates(point.latitude, point.longitude)}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            val selected = selectedLatLng ?: return@Button
                            val finalName = resolvedName?.trim()?.takeIf { it.isNotBlank() }
                                ?: formatCoordinates(selected.latitude, selected.longitude)
                            onPicked(
                                PickedLocation(
                                    name = finalName,
                                    latitude = selected.latitude,
                                    longitude = selected.longitude
                                )
                            )
                        },
                        enabled = selectedLatLng != null && !isResolving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(AppRadius.chip)
                    ) {
                        Text("使用此地点", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}