package com.khoi.handlecontrol.ui.home

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BackHand
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.khoi.handlecontrol.core.app.AppGate
import com.khoi.handlecontrol.core.app.ControlSettings
import com.khoi.handlecontrol.service.ControlStatus
import com.khoi.handlecontrol.service.HandControlAccessibilityService
import com.khoi.handlecontrol.service.HandControlForegroundService
import com.khoi.handlecontrol.ui.components.AccessibilityDisclosureDialog
import com.khoi.handlecontrol.ui.components.SectionCard
import com.khoi.handlecontrol.ui.components.StatusDotLabel
import com.khoi.handlecontrol.ui.components.gestureDisplayTitle
import com.khoi.handlecontrol.ui.components.gestureVectorIcon
import com.khoi.handlecontrol.ui.components.isPermissionGranted
import com.khoi.handlecontrol.ui.components.openAccessibilitySettings
import com.khoi.handlecontrol.ui.theme.HandControlThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private data class LaunchableApp(val packageName: String, val label: String)

@Composable
fun HomeScreen(
    onOpenGuide: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(Unit) { ControlSettings.init(context) }

    val status by HandControlForegroundService.status.collectAsState()
    val accessibilityOn by HandControlAccessibilityService.isConnected.collectAsState()
    val foregroundPkg by HandControlAccessibilityService.foregroundPackage.collectAsState()
    val filterEnabled by ControlSettings.filterEnabled.collectAsState()
    val allowedApps by ControlSettings.allowedApps.collectAsState()

    var hasCamera by remember { mutableStateOf(isPermissionGranted(context, Manifest.permission.CAMERA)) }
    var permissionMessage by remember { mutableStateOf<String?>(null) }
    var showA11yDisclosure by remember { mutableStateOf(false) }
    var showAppPicker by remember { mutableStateOf(false) }

    val installedApps by produceState<List<LaunchableApp>?>(initialValue = null) {
        value = loadLaunchableApps(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasCamera = isPermissionGranted(context, Manifest.permission.CAMERA)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasCamera = result[Manifest.permission.CAMERA] ?: hasCamera
        if (hasCamera) {
            HandControlForegroundService.start(context)
            permissionMessage = null
        } else {
            permissionMessage = "Cần quyền Camera để nhận diện cử chỉ tay trên thiết bị."
        }
    }

    fun requestTurnOn() {
        val missing = buildList {
            if (!hasCamera) add(Manifest.permission.CAMERA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !isPermissionGranted(context, Manifest.permission.POST_NOTIFICATIONS)
            ) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (missing.isEmpty()) {
            HandControlForegroundService.start(context)
            permissionMessage = null
        } else {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "hero") {
            HeroControlCard(
                status = status,
                errorText = permissionMessage ?: status.error,
                onToggle = {
                    if (status.running) HandControlForegroundService.stop(context) else requestTurnOn()
                }
            )
        }

        item(key = "live_test") {
            LiveTestCard(
                status = status,
                onOpenGuide = onOpenGuide
            )
        }

        item(key = "status_tiles") {
            SystemStatusTilesRow(
                hasCamera = hasCamera,
                cameraActive = status.cameraActive,
                aiActive = status.aiActive,
                running = status.running,
                accessibilityOn = accessibilityOn,
                onCameraClick = { if (!hasCamera) requestTurnOn() },
                onAccessibilityClick = { showA11yDisclosure = true }
            )
        }

        item(key = "allowed_apps") {
            AllowedAppsCard(
                filterEnabled = filterEnabled,
                allowedPackages = allowedApps,
                installedApps = installedApps,
                foregroundPkg = foregroundPkg,
                accessibilityOn = accessibilityOn,
                onToggleFilter = ControlSettings::setFilterEnabled,
                onOpenPicker = { showAppPicker = true }
            )
        }
    }

    if (showA11yDisclosure) {
        AccessibilityDisclosureDialog(
            onConfirm = {
                showA11yDisclosure = false
                openAccessibilitySettings(context)
            },
            onDismiss = { showA11yDisclosure = false }
        )
    }

    if (showAppPicker) {
        AllowedAppPickerDialog(
            apps = installedApps,
            allowed = allowedApps,
            onDismiss = { showAppPicker = false }
        )
    }
}

@Composable
private fun HeroControlCard(
    status: ControlStatus,
    errorText: String?,
    onToggle: () -> Unit
) {
    val ext = HandControlThemeTokens.extended
    val (badgeText, badgeColor) = when {
        !status.running -> "Đã tắt" to MaterialTheme.colorScheme.onSurfaceVariant
        status.gate == AppGate.Decision.TEST -> "Chế độ Test trong app" to MaterialTheme.colorScheme.primary
        status.gate == AppGate.Decision.ACTIVE -> "Đang hoạt động" to ext.success
        status.gate == AppGate.Decision.SCREEN_OFF -> "Tạm dừng (màn hình tắt)" to ext.warning
        else -> "Đang chờ app đã chọn" to ext.warning
    }

    SectionCard(
        borderColor = if (status.running) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.outlineVariant
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Hand Control",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                StatusDotLabel(text = badgeText, dotColor = badgeColor)
            }

            Button(
                onClick = onToggle,
                modifier = Modifier.heightIn(min = 48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (status.running) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = if (status.running) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurface
                ),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PowerSettingsNew,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (status.running) "Đang bật" else "Bật ngay",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        if (errorText != null) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun LiveTestCard(
    status: ControlStatus,
    onOpenGuide: () -> Unit
) {
    val progress by animateFloatAsState(
        targetValue = status.holdProgress.coerceIn(0f, 1f),
        label = "homeHoldProgress"
    )
    val percent = (progress * 100f).roundToInt()

    SectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.BackHand,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Chế độ Test trực tiếp",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = "Không lưu video",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        if (!status.running) {
            Text(
                text = "Bật Hand Control để thử cử chỉ trực tiếp ngay tại đây mà không tác động lên màn hình.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = onOpenGuide,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Mở Hướng dẫn & Hiệu chuẩn")
            }
            return@SectionCard
        }

        // Current detected pose + hold progress bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = status.pose?.let(::gestureVectorIcon) ?: Icons.Rounded.BackHand,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = status.pose?.let { "Dáng tay: ${gestureDisplayTitle(it)}" }
                            ?: if (status.handDetected) "Đã thấy bàn tay" else "Chưa thấy bàn tay",
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (status.pose != null) "Đang giữ $percent%" else "${status.fps} FPS",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    strokeCap = StrokeCap.Round
                )

                Text(
                    text = "Giữ nguyên dáng tay khoảng 0.5 giây để xác nhận lệnh",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Recent recognised gestures log
        Text(
            text = "CỬ CHỈ VỪA NHẬN",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (status.testLog.isEmpty()) {
            Text(
                text = "Chưa có cử chỉ nào. Hãy giơ tay cách camera 0.5–1.0 m để thử.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                status.testLog.take(3).forEach { entry ->
                    val parts = entry.split(" → ", limit = 2)
                    val gestureText = parts.getOrNull(0) ?: entry
                    val actionText = parts.getOrNull(1) ?: ""
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = gestureText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (actionText.isNotEmpty()) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = actionText,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SystemStatusTilesRow(
    hasCamera: Boolean,
    cameraActive: Boolean,
    aiActive: Boolean,
    running: Boolean,
    accessibilityOn: Boolean,
    onCameraClick: () -> Unit,
    onAccessibilityClick: () -> Unit
) {
    val ext = HandControlThemeTokens.extended
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StatusTile(
            modifier = Modifier.weight(1f),
            icon = Icons.Rounded.Videocam,
            title = "Camera",
            subtitle = when {
                !hasCamera -> "Chưa cấp"
                cameraActive -> "Đang chạy"
                else -> "Đã cấp quyền"
            },
            accent = if (hasCamera) ext.success else MaterialTheme.colorScheme.error,
            onClick = if (!hasCamera) onCameraClick else null
        )
        StatusTile(
            modifier = Modifier.weight(1f),
            icon = Icons.Rounded.Memory,
            title = "AI (Offline)",
            subtitle = when {
                aiActive -> "Đang chạy"
                running -> "Tạm nghỉ"
                else -> "Sẵn sàng"
            },
            accent = if (aiActive || !running) ext.success else ext.warning,
            onClick = null
        )
        StatusTile(
            modifier = Modifier.weight(1f),
            icon = Icons.Rounded.AccessibilityNew,
            title = "Trợ năng",
            subtitle = if (accessibilityOn) "Đã bật" else "Đang tắt • Bật",
            accent = if (accessibilityOn) ext.success else MaterialTheme.colorScheme.error,
            onClick = onAccessibilityClick
        )
    }
}

@Composable
private fun StatusTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .heightIn(min = 84.dp)
            .clip(RoundedCornerShape(14.dp))
            .let { if (onClick != null) it.clickable(onClick = onClick) else it },
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (onClick != null && accent == MaterialTheme.colorScheme.error) {
                accent.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(RoundedCornerShape(50))
                        .background(accent)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AllowedAppsCard(
    filterEnabled: Boolean,
    allowedPackages: Set<String>,
    installedApps: List<LaunchableApp>?,
    foregroundPkg: String?,
    accessibilityOn: Boolean,
    onToggleFilter: (Boolean) -> Unit,
    onOpenPicker: () -> Unit
) {
    val context = LocalContext.current

    SectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Ứng dụng được phép",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = if (filterEnabled) "Chỉ hoạt động trong app đã chọn"
                    else "Đang tắt lọc: hoạt động ở mọi ứng dụng",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = filterEnabled, onCheckedChange = onToggleFilter)
        }

        if (!filterEnabled) return@SectionCard

        if (!accessibilityOn) {
            Text(
                text = "Cần bật Dịch vụ Trợ năng để nhận biết ứng dụng đang mở.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        val selectedApps = installedApps?.filter { it.packageName in allowedPackages }.orEmpty()
        if (installedApps == null) {
            Text(
                text = "Đang tải danh sách ứng dụng…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (selectedApps.isEmpty()) {
            Text(
                text = "Chưa chọn ứng dụng nào. Nhấn \"Chọn app\" bên dưới.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                selectedApps.forEach { app ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        if (foregroundPkg != null) {
            Text(
                text = "App gần nhất: ${resolveAppLabel(context, foregroundPkg)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        OutlinedButton(
            onClick = onOpenPicker,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Icon(
                imageVector = Icons.Rounded.Apps,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text("Chọn app")
        }
    }
}

@Composable
private fun AllowedAppPickerDialog(
    apps: List<LaunchableApp>?,
    allowed: Set<String>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        title = { Text("Chọn app dùng cử chỉ") },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Xong") }
        },
        text = {
            if (apps == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else {
                val sorted = remember(apps) { apps.sortedByDescending { it.packageName in allowed } }
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    items(sorted, key = { it.packageName }) { app ->
                        val checked = app.packageName in allowed
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { ControlSettings.setAppAllowed(app.packageName, !checked) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { ControlSettings.setAppAllowed(app.packageName, it) }
                            )
                            Column(modifier = Modifier.padding(start = 4.dp)) {
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = app.packageName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    )
}

private suspend fun loadLaunchableApps(context: Context): List<LaunchableApp> = withContext(Dispatchers.IO) {
    val pm = context.packageManager
    val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    val homePkgs = pm.queryIntentActivities(homeIntent, 0).mapTo(HashSet()) { it.activityInfo.packageName }
    val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    pm.queryIntentActivities(launcherIntent, 0)
        .map { LaunchableApp(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
        .filter { it.packageName != context.packageName && it.packageName !in homePkgs }
        .distinctBy { it.packageName }
        .sortedBy { it.label.lowercase() }
}

private fun resolveAppLabel(context: Context, packageName: String): String = try {
    val pm = context.packageManager
    pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
} catch (_: PackageManager.NameNotFoundException) {
    packageName
}

