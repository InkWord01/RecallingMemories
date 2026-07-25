package com.recallingmemories.ui.map

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Route
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import android.widget.Toast
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.amap.api.maps.AMap
import com.amap.api.maps.CameraUpdateFactory
import com.amap.api.maps.TextureMapView
import com.amap.api.maps.model.LatLng
import com.amap.api.maps.model.LatLngBounds
import com.amap.api.maps.model.MarkerOptions
import com.recallingmemories.ui.component.AnimatedMapIllustration
import com.recallingmemories.ui.component.HintCard
import com.recallingmemories.ui.component.RecordHeader
import com.recallingmemories.ui.theme.AppRadius
import com.recallingmemories.ui.theme.AppSpacing
import com.recallingmemories.ui.theme.NightGoldInfo
import com.recallingmemories.ui.theme.NightGoldPrimary
import com.recallingmemories.ui.theme.NightGoldSuccess

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    onMemoryClick: (String) -> Unit = {},
    onRecordClick: () -> Unit = {},
    viewModel: MapViewModel = hiltViewModel()
) {
    val clusters by viewModel.clusters.collectAsState()
    val currentLocation by viewModel.currentLocation.collectAsState()
    val isLocationLoading by viewModel.isLocationLoading.collectAsState()
    val context = LocalContext.current

    // 运行时申请定位权限（高德地图「我的位置」蓝点需要）
    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasLocationPermission = granted
        if (granted) viewModel.fetchCurrentLocation()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        RecordHeader()

        if (clusters.isEmpty()) {
            EmptyMapState(
                onRecordClick = onRecordClick,
                onAutoLocationClick = onRecordClick,
                context = context,
                currentLocation = currentLocation,
                isLocationLoading = isLocationLoading,
                hasLocationPermission = hasLocationPermission,
                onRequestLocation = {
                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                },
                onRefreshLocation = { viewModel.fetchCurrentLocation() }
            )
        } else {
            // 有定位点时显示高德地图
            MapContent(
                clusters = clusters,
                hasLocationPermission = hasLocationPermission,
                onMemoryClick = onMemoryClick,
                onRequestLocation = {
                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                }
            )
        }
    }
}

@Composable
private fun MapContent(
    clusters: List<LocationCluster>,
    hasLocationPermission: Boolean,
    onMemoryClick: (String) -> Unit,
    onRequestLocation: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    // 立即创建 TextureMapView 并在 DisposableEffect 里 onCreate：不能等到
    // LifecycleEventObserver 的 ON_CREATE 回调——进入该页面时生命周期已过 CREATED，
    // 观察者不会补发 ON_CREATE，原实现会让 mapView 永远为 null、地图不渲染。
    val mapView = remember { TextureMapView(context) }
    // 轨迹还原：把各记忆点按时间连线。默认关，避免单点/少点时无意义连线干扰。
    var showTrajectory by rememberSaveable { mutableStateOf(false) }

    // 首次进入若无定位权限，主动申请一次。用 LaunchedEffect 触发（不要在组合体里直接调
    // ActivityResultLauncher），requested 用 rememberSaveable 防止旋转后重弹。
    var requested by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(requested, hasLocationPermission) {
        if (!requested && !hasLocationPermission) {
            requested = true
            onRequestLocation()
        }
    }

    // 转发生命周期给 TextureMapView
    DisposableEffect(lifecycleOwner) {
        mapView.onCreate(null)
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDestroy()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { mapView },
            update = { view ->
                val aMap: AMap = view.map
                aMap.uiSettings.apply {
                    isZoomControlsEnabled = true
                    isMyLocationButtonEnabled = true
                }
                // 显示蓝点定位
                aMap.isMyLocationEnabled = hasLocationPermission

                aMap.clear()
                // 记录每个 marker 对应的 cluster，点击时按最近一条记忆跳转详情。
                val markerToCluster = mutableMapOf<com.amap.api.maps.model.Marker, LocationCluster>()
                val points = clusters.mapNotNull { cluster ->
                    val latLng = LatLng(cluster.latitude, cluster.longitude)
                    val marker = aMap.addMarker(
                        MarkerOptions()
                            .position(latLng)
                            .title(cluster.title)
                            .snippet("共 ${cluster.memories.size} 条记忆")
                    )
                    marker?.let { markerToCluster[it] = cluster }
                    latLng
                }

                // 点击 marker 跳转到该 cluster 最近一条记忆详情
                aMap.setOnMarkerClickListener { marker ->
                    val cluster = markerToCluster[marker]
                    val latest = cluster?.memories?.firstOrNull()
                    if (latest != null) {
                        onMemoryClick(latest.id.toString())
                        true
                    } else {
                        false
                    }
                }
                // 自动缩放至覆盖所有点
                if (points.isNotEmpty()) {
                    val bounds = LatLngBounds.Builder()
                        .apply { points.forEach { include(it) } }
                        .build()
                    aMap.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, 80))
                }

                // 轨迹还原：按各 cluster 最早记忆时间升序连线，还原行走路线。
                if (showTrajectory && clusters.size >= 2) {
                    val ordered = clusters.sortedBy { cluster ->
                        cluster.memories.minByOrNull { it.createdAt }?.createdAt
                    }.map { LatLng(it.latitude, it.longitude) }
                    if (ordered.size >= 2) {
                        aMap.addPolyline(
                            com.amap.api.maps.model.PolylineOptions()
                                .addAll(ordered)
                                .width(12f)
                                .color(0xFF6C9CFF.toInt())
                                .setDottedLine(false)
                        )
                    }
                }
            }
        )

        // 轨迹还原开关
        FloatingActionButton(
            onClick = { showTrajectory = !showTrajectory },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
            containerColor = if (showTrajectory) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surface
            }
        ) {
            Icon(
                imageVector = Icons.Default.Route,
                contentDescription = "轨迹还原",
                tint = if (showTrajectory) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EmptyMapState(
    onRecordClick: () -> Unit,
    onAutoLocationClick: () -> Unit,
    context: android.content.Context,
    currentLocation: com.recallingmemories.ui.map.CurrentLocation?,
    isLocationLoading: Boolean,
    hasLocationPermission: Boolean,
    onRequestLocation: () -> Unit,
    onRefreshLocation: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = AppSpacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(24.dp))

        // 当前位置卡片
        CurrentLocationCard(
            currentLocation = currentLocation,
            isLocationLoading = isLocationLoading,
            hasLocationPermission = hasLocationPermission,
            onRequestLocation = onRequestLocation,
            onRefreshLocation = onRefreshLocation
        )

        Spacer(modifier = Modifier.height(24.dp))

        // 动画地图插画
        AnimatedMapIllustration()

        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = "还没有足迹",
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "记录时给个定位，这里就会浮出旅程的地图",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            lineHeight = 24.sp,
            modifier = Modifier.padding(horizontal = 20.dp)
        )

        Spacer(modifier = Modifier.height(36.dp))

        Button(
            onClick = onRecordClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(AppRadius.chip),
            colors = ButtonDefaults.buttonColors(
                containerColor = NightGoldPrimary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = null,
                modifier = Modifier.padding(end = 8.dp)
            )
            Text("去记录第一条足迹", fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
        }

        Spacer(modifier = Modifier.height(36.dp))

        HintCard(
            icon = Icons.Default.MyLocation,
            title = "自动定位",
            description = "记录时点击位置即可自动获取",
            iconBackgroundColor = NightGoldInfo.copy(alpha = 0.12f),
            iconTint = NightGoldInfo,
            onClick = onAutoLocationClick
        )

        Spacer(modifier = Modifier.height(10.dp))

        HintCard(
            icon = Icons.Default.Route,
            title = "轨迹还原",
            description = "多次记录的地点连成专属路线",
            iconBackgroundColor = NightGoldPrimary.copy(alpha = 0.1f),
            iconTint = NightGoldPrimary,
            onClick = { Toast.makeText(context, "记录带位置的回忆后，地图右下角可开启路线连成专属轨迹", Toast.LENGTH_LONG).show() }
        )

        Spacer(modifier = Modifier.height(10.dp))

        HintCard(
            icon = Icons.Default.LocationOn,
            title = "地图浏览",
            description = "在地图上回顾每一段记忆",
            iconBackgroundColor = NightGoldSuccess.copy(alpha = 0.12f),
            iconTint = NightGoldSuccess,
            onClick = { Toast.makeText(context, "记录足迹后即可在地图上浏览", Toast.LENGTH_SHORT).show() }
        )

        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = "每一步都值得被记住",
            fontSize = 12.sp,
            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 24.dp)
        )
    }
}

@Composable
private fun CurrentLocationCard(
    currentLocation: com.recallingmemories.ui.map.CurrentLocation?,
    isLocationLoading: Boolean,
    hasLocationPermission: Boolean,
    onRequestLocation: () -> Unit,
    onRefreshLocation: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AppRadius.card),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.MyLocation,
                        contentDescription = null,
                        tint = NightGoldInfo,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "当前位置",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (hasLocationPermission) {
                    IconButton(
                        onClick = onRefreshLocation,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "刷新位置",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            when {
                !hasLocationPermission -> {
                    Text(
                        text = "需要定位权限才能获取当前位置",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onRequestLocation,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(AppRadius.chip),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NightGoldPrimary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text("授予权限", fontSize = 13.sp)
                    }
                }
                isLocationLoading -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.MyLocation,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "正在获取位置...",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                currentLocation != null -> {
                    Text(
                        text = currentLocation.address ?: "未知位置",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = String.format("%.6f, %.6f", currentLocation.latitude, currentLocation.longitude),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                else -> {
                    Text(
                        text = "暂无位置信息",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
