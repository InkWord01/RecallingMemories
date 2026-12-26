package com.recallingmemories.ui.map

import android.Manifest
import android.content.ComponentCallbacks2
import android.content.Context
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Search
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import android.util.Log
import android.widget.Toast
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.amap.api.maps.model.Marker
import com.amap.api.maps.model.MarkerOptions
import com.amap.api.maps.model.MyLocationStyle
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.Attachment
import com.recallingmemories.domain.usecase.LocationClusterer
import com.recallingmemories.domain.usecase.MapMarkerPolicy
import com.recallingmemories.service.AttachmentStore
import com.recallingmemories.service.PrivacyConsentManager
import com.recallingmemories.ui.component.AnimatedMapIllustration
import com.recallingmemories.ui.component.HintCard
import com.recallingmemories.ui.component.RecordHeader
import com.recallingmemories.ui.component.rememberMarkdownText
import com.recallingmemories.ui.component.recappBackground
import com.recallingmemories.ui.theme.AppRadius
import com.recallingmemories.ui.theme.AppSpacing
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    onMemoryClick: (String) -> Unit = {},
    onRecordClick: () -> Unit = {},
    onRecordWithLocation: () -> Unit = onRecordClick,
    onSearchClick: (() -> Unit)? = null,
    viewModel: MapViewModel = hiltViewModel()
) {
    val clusters by viewModel.clusters.collectAsState()
    val unlocatedMemories by viewModel.unlocatedMemories.collectAsState()
    val backfillingMemoryId by viewModel.backfillingMemoryId.collectAsState()
    val currentLocation by viewModel.currentLocation.collectAsState()
    val isLocationLoading by viewModel.isLocationLoading.collectAsState()
    var showUnlocatedSheet by rememberSaveable { mutableStateOf(false) }
    var locationQuery by rememberSaveable { mutableStateOf("") }
    // 所有进入详情的入口（标记点击 / 聚合弹层 / 无地点列表）统一延迟到下一帧再导航，
    // 避开高德 Marker 点击回调内部或 ModalBottomSheet 退场动画期间直接跳转导致的偶发闪退。
    var pendingMemoryId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(pendingMemoryId) {
        val memoryId = pendingMemoryId ?: return@LaunchedEffect
        delay(120)
        pendingMemoryId = null
        onMemoryClick(memoryId)
    }
    val openMemoryDeferred: (String) -> Unit = { memoryId -> pendingMemoryId = memoryId }
    val filteredClusters = remember(clusters, locationQuery) {
        clusters.filter { LocationClusterer.matchesQuery(it.title, locationQuery) }
    }
    val context = LocalContext.current
    val locationPermissions = remember {
        arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
    }

    // 未同意隐私说明前不初始化高德地图 SDK；用户可在此页主动同意后启用。
    var privacyAccepted by remember { mutableStateOf(PrivacyConsentManager.isAccepted(context)) }
    // 统一按 FINE 或 COARSE 任一授权判断定位权限，并同时申请两者（Android 12+ 可选精确/大致位置）。
    var hasLocationPermission by remember {
        mutableStateOf(hasAnyLocationPermission(context))
    }
    // 从系统设置页授权返回后同步权限状态，避免页面仍停留在未授权态。
    val screenLifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(screenLifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = hasAnyLocationPermission(context)
                if (granted != hasLocationPermission) {
                    hasLocationPermission = granted
                    if (granted) viewModel.fetchCurrentLocation()
                }
            }
        }
        screenLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { screenLifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val granted = hasAnyLocationPermission(context)
        hasLocationPermission = granted
        if (granted) viewModel.fetchCurrentLocation()
    }

    if (!privacyAccepted) {
        MapPrivacyGate(
            onSearchClick = onSearchClick,
            onAccept = {
                if (PrivacyConsentManager.accept(context)) {
                    privacyAccepted = true
                    // 同意隐私说明后直接衔接权限申请与定位，减少用户再找一次按钮。
                    if (hasLocationPermission) {
                        viewModel.fetchCurrentLocation()
                    } else {
                        locationPermissionLauncher.launch(locationPermissions)
                    }
                } else {
                    Toast.makeText(context, "启用失败，请稍后重试", Toast.LENGTH_SHORT).show()
                }
            }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .recappBackground()
    ) {
        RecordHeader(onSearchClick = onSearchClick)

        if (unlocatedMemories.isNotEmpty()) {
            UnlocatedMemoriesBanner(
                count = unlocatedMemories.size,
                onClick = { showUnlocatedSheet = true }
            )
        }

        if (clusters.isEmpty()) {
            EmptyMapState(
                onAutoLocationClick = onRecordWithLocation,
                context = context,
                currentLocation = currentLocation,
                isLocationLoading = isLocationLoading,
                hasLocationPermission = hasLocationPermission,
                onRequestLocation = { locationPermissionLauncher.launch(locationPermissions) },
                onRefreshLocation = { viewModel.fetchCurrentLocation() }
            )
        } else {
            if (clusters.isNotEmpty()) {
                OutlinedTextField(
                    value = locationQuery,
                    onValueChange = { locationQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    placeholder = { Text("搜索地点，如玄武湖") },
                    leadingIcon = {
                        Icon(Icons.Outlined.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (locationQuery.isNotEmpty()) {
                            IconButton(onClick = { locationQuery = "" }) {
                                Icon(Icons.Outlined.Clear, contentDescription = "清除地点搜索")
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)
                )
            }

            if (locationQuery.isNotBlank() && filteredClusters.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "没有匹配「${locationQuery.trim()}」的地点",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "试试其它关键词，或清除搜索查看全部足迹",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    TextButton(onClick = { locationQuery = "" }) {
                        Text("清除搜索")
                    }
                }
            } else {
                // 有定位点时显示高德地图（支持按地点名称筛选标记）
                MapContent(
                    clusters = filteredClusters,
                    hasLocationPermission = hasLocationPermission,
                    currentLocation = currentLocation,
                    onMemoryClick = openMemoryDeferred,
                    onRequestLocation = { locationPermissionLauncher.launch(locationPermissions) },
                    onRenameLocation = { cluster, newName, onResult ->
                        viewModel.renameLocation(cluster, newName, onResult)
                    },
                    onRemoveLocation = { cluster, onResult ->
                        viewModel.removeLocation(cluster, onResult)
                    }
                )
            }
        }
    }

    if (showUnlocatedSheet) {
        UnlocatedMemoriesSheet(
            memories = unlocatedMemories,
            hasLocationPermission = hasLocationPermission,
            backfillingId = backfillingMemoryId,
            onRequestPermission = { locationPermissionLauncher.launch(locationPermissions) },
            onBackfill = { memory ->
                viewModel.backfillWithCurrentLocation(memory) { _, message ->
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }
            },
            onMemoryClick = openMemoryDeferred,
            onDismiss = { showUnlocatedSheet = false }
        )
    }
}

/** 按「最新记忆优先」查找该打卡点可用的照片缩略图/原图文件；找不到时返回 null。 */
private fun findClusterPhotoFile(cluster: LocationCluster): File? {
    val orderedMemories = cluster.memories.sortedByDescending { it.createdAt.time }
    for (memory in orderedMemories) {
        for (attachment in memory.sortedAttachments) {
            if (attachment.kind != Attachment.Kind.PHOTO &&
                attachment.kind != Attachment.Kind.LIVE_PHOTO
            ) {
                continue
            }
            val candidates = listOfNotNull(
                attachment.thumbnailPath?.takeIf { it.isNotBlank() },
                attachment.path.takeIf { it.isNotBlank() }
            )
            for (candidate in candidates) {
                val file = runCatching { AttachmentStore.resolveFile(candidate) }.getOrNull()
                if (file != null && file.exists() && file.length() > 0L) return file
            }
        }
    }
    return null
}

private fun hasAnyLocationPermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == android.content.pm.PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
}

@Composable
private fun MapPrivacyGate(
    onSearchClick: (() -> Unit)?,
    onAccept: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .recappBackground()
    ) {
        RecordHeader(onSearchClick = onSearchClick)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = AppSpacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.LocationOn,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(36.dp)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "开启足迹地图",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "启用前需同意高德地图 / 定位 SDK 按隐私协议处理设备信息、网络信息与位置信息。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = onAccept,
                shape = RoundedCornerShape(AppRadius.chip),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "同意并启用地图定位",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

/** 持有 TextureMapView 的创建/恢复/销毁状态，保证生命周期调用顺序合法且不重复。 */
private class MapViewHolder(context: Context) {
    val mapView = TextureMapView(context)
    private var created = false
    private var resumed = false
    private var destroyed = false

    fun ensureCreated() {
        if (!created && !destroyed) {
            created = true
            runCatching { mapView.onCreate(Bundle()) }
        }
    }

    fun resume() {
        ensureCreated()
        if (created && !destroyed && !resumed) {
            resumed = true
            runCatching { mapView.onResume() }
        }
    }

    fun pause() {
        if (created && !destroyed && resumed) {
            resumed = false
            runCatching { mapView.onPause() }
        }
    }

    fun saveState() {
        if (created && !destroyed) {
            runCatching { mapView.onSaveInstanceState(Bundle()) }
        }
    }

    fun destroyOnce() {
        if (!destroyed) {
            pause()
            destroyed = true
            runCatching { mapView.onDestroy() }
        }
    }

    /** 地图 UI 与定位图层只需配置一次，避免每次重组重复 setMyLocationEnabled 触发高德重置视角。 */
    var uiConfigured = false
    var appliedLocationPermission: Boolean? = null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MapContent(
    clusters: List<LocationCluster>,
    hasLocationPermission: Boolean,
    currentLocation: CurrentLocation?,
    onMemoryClick: (String) -> Unit,
    onRequestLocation: () -> Unit,
    onRenameLocation: (LocationCluster, String, (Boolean, String) -> Unit) -> Unit,
    onRemoveLocation: (LocationCluster, (Boolean, String) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mapHolder = remember(context) { MapViewHolder(context) }
    val mapView = mapHolder.mapView
    var aMapRef by remember { mutableStateOf<AMap?>(null) }
    // 轨迹还原：把各记忆点按时间连线。默认关，避免单点/少点时无意义连线干扰。
    var showTrajectory by rememberSaveable { mutableStateOf(false) }
    // 同一地点存在多条记忆时，先弹出列表让用户选择，而不是强行打开最新一条。
    var selectedCluster by remember { mutableStateOf<LocationCluster?>(null) }
    var showLocationList by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<LocationCluster?>(null) }
    var removeTarget by remember { mutableStateOf<LocationCluster?>(null) }

    LaunchedEffect(clusters.size) {
        if (clusters.size < 2) showTrajectory = false
    }

    // 首次进入若无定位权限，主动申请一次。用 LaunchedEffect 触发（不要在组合体里直接调
    // ActivityResultLauncher），requested 用 rememberSaveable 防止旋转后重弹。
    var requested by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(requested, hasLocationPermission) {
        if (!requested && !hasLocationPermission) {
            requested = true
            onRequestLocation()
        }
    }

    // 转发生命周期给 TextureMapView；暂停/保存/销毁均在 MapViewHolder 内做幂等保护，
    // 真正的 onDestroy 放到 AndroidView.onRelease（视图脱离组合之后），避免原生视图仍挂载时被销毁。
    DisposableEffect(mapHolder, lifecycleOwner) {
        mapHolder.ensureCreated()
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapHolder.resume()
                Lifecycle.Event.ON_PAUSE -> {
                    mapHolder.saveState()
                    mapHolder.pause()
                }
                Lifecycle.Event.ON_DESTROY -> mapHolder.destroyOnce()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            mapHolder.resume()
        }

        val componentCallbacks = object : ComponentCallbacks2 {
            override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {}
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
            runCatching { context.applicationContext.unregisterComponentCallbacks(componentCallbacks) }
            mapHolder.saveState()
            mapHolder.pause()
        }
    }

    // 仅在 clusters、轨迹开关、主题色或失败重试时重建 marker / 调整相机；仅切换轨迹时不重置相机。
    var renderedClusters by remember { mutableStateOf<List<LocationCluster>?>(null) }
    var renderedSignature by remember { mutableStateOf<String?>(null) }
    var renderRetryTick by remember { mutableStateOf(0) }
    val retryState = remember { intArrayOf(0) }
    val markerToCluster = remember { mutableMapOf<Marker, LocationCluster>() }
    val trailColor = MaterialTheme.colorScheme.primary.toArgb()
    val markerColor = MaterialTheme.colorScheme.primary.toArgb()
    // 强引用位图与描述符，防止 GC 回收底层 Bitmap 后高德地图上的标记凭空消失。
    val markerCache = remember(markerColor) {
        mutableMapOf<String, MapMarkerFactory.MarkerVisual>()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { _ ->
                mapHolder.ensureCreated()
                mapView
            },
            onRelease = { mapHolder.destroyOnce() },
            update = { view ->
                // 地图可能仍处于初始化中或已被销毁，安全判空避免快速切换 Tab 时闪退。
                val aMap: AMap = runCatching { view.map }.getOrNull() ?: return@AndroidView
                aMapRef = aMap
                if (!mapHolder.uiConfigured) {
                    runCatching {
                        aMap.uiSettings.apply {
                            // 关闭高德默认缩放按钮、定位按钮和指南针，改用页面下方自定义样式控件，避免与浮层重叠。
                            isZoomControlsEnabled = false
                            isMyLocationButtonEnabled = false
                            isCompassEnabled = false
                            isScaleControlsEnabled = false
                        }
                    }
                    mapHolder.uiConfigured = true
                }
                if (mapHolder.appliedLocationPermission != hasLocationPermission) {
                    runCatching {
                        if (hasLocationPermission) {
                            // 只展示定位蓝点，不让高德在首次定位成功时自动把相机拉回当前位置、打断标记浏览。
                            aMap.myLocationStyle = MyLocationStyle()
                                .myLocationType(MyLocationStyle.LOCATION_TYPE_SHOW)
                                .showMyLocation(true)
                        }
                        aMap.isMyLocationEnabled = hasLocationPermission
                    }
                    mapHolder.appliedLocationPermission = hasLocationPermission
                }

                // 点击 marker：单条记忆直接进详情（由 MapScreen 统一延迟到下一帧导航）；
                // 同地点多条先弹列表供选择。
                aMap.setOnMarkerClickListener { marker ->
                    val cluster = markerToCluster[marker]
                    if (cluster != null && cluster.memories.isNotEmpty()) {
                        if (cluster.memories.size == 1) {
                            onMemoryClick(cluster.memories.first().id.toString())
                        } else {
                            selectedCluster = cluster
                        }
                        true
                    } else {
                        false
                    }
                }

                val signature = "${clusters.hashCode()}|$showTrajectory|$trailColor|$markerColor|$renderRetryTick"
                if (renderedSignature == signature) {
                    return@AndroidView
                }
                val clustersChanged = renderedClusters != clusters
                val renderResult = runCatching {
                    aMap.clear()
                    markerToCluster.clear()
                    if (markerCache.size > 64) markerCache.clear()
                    val points = mutableListOf<LatLng>()
                    clusters.forEach { cluster ->
                        val latLng = LatLng(cluster.latitude, cluster.longitude)
                        val count = cluster.memories.size
                        val previewMemory = cluster.memories.maxByOrNull { it.createdAt.time }
                            ?: cluster.memories.firstOrNull()
                        val title = MapMarkerPolicy.markerTitle(
                            locationName = cluster.title,
                            memoryText = previewMemory?.text.orEmpty()
                        )
                        val subtitle = MapMarkerPolicy.markerSubtitle(
                            memoryText = previewMemory?.text.orEmpty(),
                            count = count
                        )
                        val photoFile = findClusterPhotoFile(cluster)
                        val cacheKey = listOf(
                            cluster.latitude,
                            cluster.longitude,
                            title,
                            subtitle,
                            count,
                            photoFile?.absolutePath ?: "-",
                            markerColor
                        ).joinToString("|")
                        val visual = markerCache.getOrPut(cacheKey) {
                            MapMarkerFactory.createMarker(
                                context = context,
                                accentColor = markerColor,
                                title = title,
                                subtitle = subtitle,
                                photoFile = photoFile
                            )
                        }
                        val marker = aMap.addMarker(
                            MarkerOptions()
                                .position(latLng)
                                .anchor(0.5f, 1f)
                                .icon(visual.descriptor)
                                .title(title)
                                .snippet(subtitle)
                        )
                        if (marker != null) {
                            markerToCluster[marker] = cluster
                            points += latLng
                        }
                    }
                    if (clusters.isNotEmpty() && points.size < clusters.size) {
                        error("地图标记未全部添加成功（${points.size}/${clusters.size}），稍后重试")
                    }

                    // 自动定位相机：仅一个地点时聚焦到该点，避免 LatLngBounds 单点失效导致标记跑出屏幕。
                    if (points.isNotEmpty() && clustersChanged) {
                        if (MapMarkerPolicy.shouldFitBounds(points.size)) {
                            val bounds = LatLngBounds.Builder()
                                .apply { points.forEach { include(it) } }
                                .build()
                            aMap.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 96))
                        } else {
                            aMap.animateCamera(
                                CameraUpdateFactory.newLatLngZoom(
                                    points.first(),
                                    MapMarkerPolicy.SINGLE_POINT_ZOOM
                                )
                            )
                        }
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
                                    .color(trailColor)
                                    .setDottedLine(false)
                            )
                        }
                    }
                }
                if (renderResult.isSuccess) {
                    retryState[0] = 0
                    renderedClusters = clusters
                    renderedSignature = signature
                } else {
                    Log.w("MapScreen", "地图标记渲染失败，准备重试", renderResult.exceptionOrNull())
                    if (retryState[0] < 3) {
                        retryState[0] += 1
                        view.postDelayed({ renderRetryTick += 1 }, 450L)
                    }
                }
            }
        )

        // 顶部悬浮条：左侧足迹摘要，右侧地点列表入口；等高对齐，避开高德默认控件。
        val totalMemories = clusters.sumOf { it.memories.size }
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(AppRadius.card),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "我的足迹",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            text = "${clusters.size} 个地点 · $totalMemories 条记忆",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Surface(
                onClick = { showLocationList = true },
                shape = RoundedCornerShape(AppRadius.card),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.List,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "地点列表",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
        }

        // 至少两个地点时才显示轨迹开关，放到左下角，避免和右下角缩放控件重叠。
        if (clusters.size >= 2) {
            Surface(
                onClick = { showTrajectory = !showTrajectory },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp),
                shape = RoundedCornerShape(AppRadius.chip),
                color = if (showTrajectory) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surface
                },
                contentColor = if (showTrajectory) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                border = if (showTrajectory) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Route,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (showTrajectory) "隐藏轨迹" else "轨迹还原",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // 右下角自定义地图控件：我的位置 / 放大 / 缩小
        Surface(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp),
            shape = RoundedCornerShape(AppRadius.chip),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = {
                        if (currentLocation != null && hasLocationPermission) {
                            runCatching {
                                aMapRef?.animateCamera(
                                    CameraUpdateFactory.newLatLngZoom(
                                        LatLng(currentLocation.latitude, currentLocation.longitude),
                                        16.5f
                                    )
                                )
                            }
                        } else {
                            onRequestLocation()
                        }
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MyLocation,
                        contentDescription = "定位到我的位置",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                HorizontalDivider(
                    modifier = Modifier.width(24.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
                IconButton(
                    onClick = {
                        runCatching { aMapRef?.animateCamera(CameraUpdateFactory.zoomIn()) }
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "放大地图",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = {
                        runCatching { aMapRef?.animateCamera(CameraUpdateFactory.zoomOut()) }
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Remove,
                        contentDescription = "缩小地图",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        selectedCluster?.let { cluster ->
            ModalBottomSheet(
                onDismissRequest = { selectedCluster = null },
                containerColor = MaterialTheme.colorScheme.background
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 32.dp)
                ) {
                    Text(
                        text = cluster.title,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "共 ${cluster.memories.size} 条记忆，选择一条查看",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TextButton(onClick = { renameTarget = cluster }) {
                            Text("重命名地点")
                        }
                        TextButton(onClick = { removeTarget = cluster }) {
                            Text("移除地点", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    val timeFormat = SimpleDateFormat("yyyy年M月d日 HH:mm", Locale.CHINA)
                    cluster.memories.forEach { memory ->
                        Surface(
                            onClick = {
                                selectedCluster = null
                                onMemoryClick(memory.id.toString())
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(AppRadius.card),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                ) {
                                    Text(
                                        text = timeFormat.format(memory.createdAt),
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = rememberMarkdownText(memory.text.ifBlank { "查看这条记忆" }),
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }

        if (showLocationList) {
            ModalBottomSheet(
                onDismissRequest = { showLocationList = false },
                containerColor = MaterialTheme.colorScheme.background
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 32.dp)
                ) {
                    Text(
                        text = "地点列表",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "共 ${clusters.size} 个地点，点击查看全部记忆或管理地点",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    val listDateFormat = SimpleDateFormat("yyyy年M月d日", Locale.CHINA)
                    clusters.forEach { cluster ->
                        val latestMillis = cluster.memories.maxOfOrNull { it.createdAt.time }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(AppRadius.card),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    onClick = {
                                        showLocationList = false
                                        selectedCluster = cluster
                                    },
                                    modifier = Modifier.weight(1f),
                                    color = androidx.compose.ui.graphics.Color.Transparent
                                ) {
                                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                        Text(
                                            text = cluster.title,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = "${cluster.memories.size} 条记忆" +
                                                (latestMillis?.let { " · 最近 ${listDateFormat.format(java.util.Date(it))}" } ?: ""),
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(onClick = {
                                    showLocationList = false
                                    renameTarget = cluster
                                }) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "重命名地点 ${cluster.title}",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(onClick = {
                                    showLocationList = false
                                    removeTarget = cluster
                                }) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "移除地点 ${cluster.title}",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }

        renameTarget?.let { cluster ->
            var newName by remember(cluster) { mutableStateOf(cluster.title) }
            AlertDialog(
                onDismissRequest = { renameTarget = null },
                title = { Text("重命名地点") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "将把「${cluster.title}」下 ${cluster.memories.size} 条记忆的地点名称统一修改，坐标保持不变。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("地点名称") }
                        )
                    }
                },
                confirmButton = {
                    val normalized = LocationClusterer.normalizeEditableName(newName)
                    TextButton(
                        enabled = normalized != null && normalized != cluster.title,
                        onClick = {
                            val targetName = LocationClusterer.normalizeEditableName(newName)
                            if (targetName != null) {
                                onRenameLocation(cluster, targetName) { success, message ->
                                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                                    if (success) {
                                        renameTarget = null
                                        selectedCluster = null
                                    }
                                }
                            }
                        }
                    ) {
                        Text("保存")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { renameTarget = null }) {
                        Text("取消")
                    }
                }
            )
        }

        removeTarget?.let { cluster ->
            AlertDialog(
                onDismissRequest = { removeTarget = null },
                title = { Text("移除这个地点？") },
                text = {
                    Text(
                        "将清除「${cluster.title}」下 ${cluster.memories.size} 条记忆的地点与坐标，记忆正文、标签和附件不会受影响；之后可在无地点记忆中重新补录。"
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        onRemoveLocation(cluster) { success, message ->
                            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                            if (success) {
                                removeTarget = null
                                selectedCluster = null
                            }
                        }
                    }) {
                        Text("移除", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { removeTarget = null }) {
                        Text("取消")
                    }
                }
            )
        }
    }
}

@Composable
private fun EmptyMapState(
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
        Spacer(modifier = Modifier.height(16.dp))

        // 当前位置卡片
        CurrentLocationCard(
            currentLocation = currentLocation,
            isLocationLoading = isLocationLoading,
            hasLocationPermission = hasLocationPermission,
            onRequestLocation = onRequestLocation,
            onRefreshLocation = onRefreshLocation
        )

        Spacer(modifier = Modifier.height(28.dp))

        // 虚线墨迹轨迹插画
        AnimatedMapIllustration()

        Spacer(modifier = Modifier.height(28.dp))

        Text(
            text = "还没有足迹",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "记录时给个定位，这里就会浮出旅程的地图",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 20.dp)
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onAutoLocationClick,
            shape = RoundedCornerShape(AppRadius.chip),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Icon(
                imageVector = Icons.Outlined.Edit,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "去记录第一条足迹",
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(modifier = Modifier.height(28.dp))

        // 三条提示收进一张纸面卡片，行间用缩进发丝线分隔
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(AppRadius.card),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column {
                HintCard(
                    icon = Icons.Outlined.MyLocation,
                    title = "自动定位",
                    description = "点击即进入记录页并自动获取当前位置",
                    onClick = onAutoLocationClick
                )
                HorizontalDivider(
                    modifier = Modifier.padding(start = 50.dp),
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                HintCard(
                    icon = Icons.Outlined.Route,
                    title = "轨迹还原",
                    description = "多次记录的地点连成专属路线",
                    onClick = { Toast.makeText(context, "记录带位置的回忆后，地图右下角可开启路线连成专属轨迹", Toast.LENGTH_LONG).show() }
                )
                HorizontalDivider(
                    modifier = Modifier.padding(start = 50.dp),
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                HintCard(
                    icon = Icons.Outlined.LocationOn,
                    title = "地图浏览",
                    description = "在地图上回顾每一段记忆",
                    onClick = { Toast.makeText(context, "记录足迹后即可在地图上浏览", Toast.LENGTH_SHORT).show() }
                )
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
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
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "当前位置",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )

                if (hasLocationPermission) {
                    IconButton(
                        onClick = onRefreshLocation,
                        enabled = !isLocationLoading,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "刷新位置",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            when {
                !hasLocationPermission -> {
                    Text(
                        text = "需要定位权限才能获取当前位置",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onRequestLocation,
                        shape = RoundedCornerShape(AppRadius.chip),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text("授予权限", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
                isLocationLoading -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "正在获取位置…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                currentLocation != null -> {
                    Text(
                        text = currentLocation.address ?: "未知位置",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = String.format("%.6f, %.6f", currentLocation.latitude, currentLocation.longitude),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                else -> {
                    Text(
                        text = "暂无位置信息",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun UnlocatedMemoriesBanner(
    count: Int,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.lg)
            .padding(bottom = 8.dp),
        shape = RoundedCornerShape(AppRadius.card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "$count 条记忆还没有地点",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "补录地点",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary
            )
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnlocatedMemoriesSheet(
    memories: List<Memory>,
    hasLocationPermission: Boolean,
    backfillingId: String?,
    onRequestPermission: () -> Unit,
    onBackfill: (Memory) -> Unit,
    onMemoryClick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val displayedMemories = remember(memories, query) {
        LocationClusterer.searchUnlocated(memories, query)
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = "无地点记忆",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "共 ${memories.size} 条，补充地点后会立即出现在足迹地图上",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!hasLocationPermission) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(AppRadius.card),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "补充到当前位置需要定位权限",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onRequestPermission) {
                            Text("授予权限", fontSize = 12.sp)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            if (memories.isNotEmpty()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("搜索无地点记忆的文字或原地点") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Outlined.Clear, contentDescription = "清除无地点搜索")
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
            if (memories.isEmpty()) {
                Text(
                    text = "所有记忆都已经有地点了",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp)
                )
            } else if (displayedMemories.isEmpty()) {
                Text(
                    text = "没有匹配「${query.trim()}」的无地点记忆",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp)
                )
                TextButton(
                    onClick = { query = "" },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text("清除搜索")
                }
            } else {
                if (query.isNotBlank()) {
                    Text(
                        text = "找到 ${displayedMemories.size} 条 · 共 ${memories.size} 条无地点记忆",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                val timeFormat = SimpleDateFormat("yyyy年M月d日 HH:mm", Locale.CHINA)
                displayedMemories.forEach { memory ->
                    val id = memory.id.toString()
                    val loading = backfillingId == id
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(AppRadius.card),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = timeFormat.format(memory.createdAt),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                if (memory.isFavorite) {
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = "已收藏",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text(
                                    text = "去详情手动选点 ›",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clickable {
                                            onDismiss()
                                            onMemoryClick(id)
                                        }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = rememberMarkdownText(memory.text.ifBlank { "（无文字内容）" }),
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            val rawLocation = memory.locationName?.trim()?.takeIf { it.isNotBlank() }
                            if (rawLocation != null) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.LocationOn,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "原文字地点：$rawLocation",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = { onBackfill(memory) },
                                enabled = backfillingId == null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp),
                                shape = RoundedCornerShape(AppRadius.chip),
                                contentPadding = PaddingValues(horizontal = 16.dp)
                            ) {
                                if (loading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("正在获取当前位置…", fontSize = 13.sp)
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.MyLocation,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "补到当前位置",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }
    }
}
