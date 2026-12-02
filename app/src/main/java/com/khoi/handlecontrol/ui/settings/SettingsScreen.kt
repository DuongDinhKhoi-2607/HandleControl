package com.khoi.handlecontrol.ui.settings

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.khoi.handlecontrol.core.app.ControlSettings
import com.khoi.handlecontrol.core.gesture.Sensitivity
import com.khoi.handlecontrol.service.HandControlAccessibilityService
import com.khoi.handlecontrol.ui.components.AccessibilityDisclosureDialog
import com.khoi.handlecontrol.ui.components.OemBatteryGuideDialog
import com.khoi.handlecontrol.ui.components.SectionCard
import com.khoi.handlecontrol.ui.components.isPermissionGranted
import com.khoi.handlecontrol.ui.components.openAccessibilitySettings
import com.khoi.handlecontrol.ui.components.openAppSettings
import com.khoi.handlecontrol.ui.theme.HandControlThemeTokens

private val BATTERY_STOP_OPTIONS = listOf(
    5 to "5 phút",
    10 to "10 phút",
    15 to "15 phút",
    0 to "Không"
)

@Composable
fun SettingsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(Unit) { ControlSettings.init(context) }

    val gestureSettings by ControlSettings.gestureSettings.collectAsState()
    val autoStopMinutes by ControlSettings.autoStopMinutes.collectAsState()
    val accessibilityOn by HandControlAccessibilityService.isConnected.collectAsState()

    var hasCamera by remember { mutableStateOf(isPermissionGranted(context, Manifest.permission.CAMERA)) }
    var showOemBanner by remember { mutableStateOf(true) }
    var showOemDialog by remember { mutableStateOf(false) }
    var showA11yDisclosure by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasCamera = isPermissionGranted(context, Manifest.permission.CAMERA)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCamera = granted
        if (!granted) openAppSettings(context)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "sensitivity") {
            SensitivityCard(
                selected = gestureSettings.sensitivity,
                onSelect = ControlSettings::setSensitivity
            )
        }

        item(key = "battery") {
            BatterySaverCard(
                selectedMinutes = autoStopMinutes,
                onSelect = ControlSettings::setAutoStopMinutes
            )
        }

        item(key = "permissions") {
            PermissionsAndOemCard(
                hasCamera = hasCamera,
                accessibilityOn = accessibilityOn,
                showOemBanner = showOemBanner,
                onRequestCamera = { cameraLauncher.launch(Manifest.permission.CAMERA) },
                onRequestAccessibility = { showA11yDisclosure = true },
                onDismissOemBanner = { showOemBanner = false },
                onOpenOemGuide = { showOemDialog = true }
            )
        }

        item(key = "reset") {
            Button(
                onClick = { showResetConfirm = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Khôi phục cài đặt gốc", style = MaterialTheme.typography.labelLarge)
            }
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

    if (showOemDialog) {
        OemBatteryGuideDialog(onDismiss = { showOemDialog = false })
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            title = { Text("Khôi phục cài đặt gốc?") },
            text = {
                Text(
                    "Độ nhạy, danh sách cử chỉ đang bật, hành động đã gán và thời gian tự tắt sẽ trở về mặc định như ban đầu."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        ControlSettings.resetGestureSettings()
                        ControlSettings.setAutoStopMinutes(ControlSettings.DEFAULT_AUTO_STOP_MINUTES)
                        ControlSettings.setFilterEnabled(true)
                        showResetConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Khôi phục")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Hủy") }
            }
        )
    }
}

@Composable
private fun SensitivityCard(
    selected: Sensitivity,
    onSelect: (Sensitivity) -> Unit
) {
    val options = Sensitivity.entries
    SectionCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text("Độ nhạy", style = MaterialTheme.typography.titleMedium)
        }

        Text(
            text = "Chọn mức độ phản hồi khi nhận diện cử chỉ tay phù hợp với thói quen sử dụng.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, item ->
                SegmentedButton(
                    selected = item == selected,
                    onClick = { onSelect(item) },
                    shape = SegmentedButtonDefaults.itemShape(index, options.size),
                    icon = {},
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primary,
                        activeContentColor = MaterialTheme.colorScheme.onPrimary,
                        inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        activeBorderColor = MaterialTheme.colorScheme.primary,
                        inactiveBorderColor = MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Text(item.label, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        Text(
            text = when (selected) {
                Sensitivity.LOW -> "Giữ lâu hơn một chút để giảm tối đa nhận nhầm."
                Sensitivity.MEDIUM -> "Cân bằng giữa phản hồi nhanh và độ ổn định (khuyên dùng)."
                Sensitivity.HIGH -> "Phản hồi nhanh với thời gian giữ ngắn hơn."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun BatterySaverCard(
    selectedMinutes: Int,
    onSelect: (Int) -> Unit
) {
    SectionCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.BatterySaver,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text("Tiết kiệm pin", style = MaterialTheme.typography.titleMedium)
        }

        Text(
            text = "Tự động tắt nhận diện khi không thấy tay sau:",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            BATTERY_STOP_OPTIONS.forEachIndexed { index, (minutes, label) ->
                SegmentedButton(
                    selected = selectedMinutes == minutes,
                    onClick = { onSelect(minutes) },
                    shape = SegmentedButtonDefaults.itemShape(index, BATTERY_STOP_OPTIONS.size),
                    icon = {},
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primary,
                        activeContentColor = MaterialTheme.colorScheme.onPrimary,
                        inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        activeBorderColor = MaterialTheme.colorScheme.primary,
                        inactiveBorderColor = MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Text(label, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        Text(
            text = if (selectedMinutes == 0) {
                "Không tự tắt — camera tự ngắt khi tắt màn hình và giảm xuống ~5 FPS khi không thấy tay."
            } else {
                "Tự tắt camera sau $selectedMinutes phút không thấy tay. Màn hình khóa luôn tự ngắt camera ngay."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PermissionsAndOemCard(
    hasCamera: Boolean,
    accessibilityOn: Boolean,
    showOemBanner: Boolean,
    onRequestCamera: () -> Unit,
    onRequestAccessibility: () -> Unit,
    onDismissOemBanner: () -> Unit,
    onOpenOemGuide: () -> Unit
) {
    val ext = HandControlThemeTokens.extended
    val grantedCount = (if (hasCamera) 1 else 0) + (if (accessibilityOn) 1 else 0)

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
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text("Quyền & Chống tắt nền", style = MaterialTheme.typography.titleMedium)
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (grantedCount == 2) ext.successContainer else MaterialTheme.colorScheme.errorContainer
            ) {
                Text(
                    text = "$grantedCount/2 Đã cấp",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (grantedCount == 2) ext.onSuccessContainer else MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        PermissionRowItem(
            icon = Icons.Rounded.Videocam,
            title = "Quyền Camera",
            subtitle = "Xử lý trực tiếp trên máy, không lưu hình",
            granted = hasCamera,
            grantedLabel = "Đã cấp",
            deniedLabel = "Cấp quyền",
            onClick = onRequestCamera
        )

        PermissionRowItem(
            icon = Icons.Rounded.AccessibilityNew,
            title = "Dịch vụ Trợ năng",
            subtitle = "Thực hiện cuộn, vuốt và quay lại",
            granted = accessibilityOn,
            grantedLabel = "Đã bật",
            deniedLabel = "Bật ngay",
            onClick = onRequestAccessibility
        )

        // Prominent disclosure summary
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                    RoundedCornerShape(12.dp)
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Lưu ý công bố quyền:",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Ứng dụng chỉ sử dụng Dịch vụ Trợ năng để thực thi thao tác điều hướng theo cử chỉ tay, không thu thập hay chia sẻ dữ liệu cá nhân.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }

        // OEM background-kill guidance banner
        if (showOemBanner) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ext.warningContainer)
                    .border(1.dp, ext.warning.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = ext.warning,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Hướng dẫn chống tắt nền (OEM)",
                            style = MaterialTheme.typography.titleSmall,
                            color = ext.onWarningContainer
                        )
                    }
                    IconButton(
                        onClick = onDismissOemBanner,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Ẩn hướng dẫn",
                            tint = ext.onWarningContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Text(
                    text = "Dành cho máy Samsung, Xiaomi, OPPO, Vivo để tránh bị hệ thống tự động tắt khi chạy ngầm.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.onWarningContainer.copy(alpha = 0.9f)
                )

                OutlinedButton(
                    onClick = onOpenOemGuide,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ext.warning.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ext.onWarningContainer)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Xem hướng dẫn ghim app", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun PermissionRowItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    grantedLabel: String,
    deniedLabel: String,
    onClick: () -> Unit
) {
    val ext = HandControlThemeTokens.extended
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (granted) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = ext.success,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = if (granted) grantedLabel else deniedLabel,
                style = MaterialTheme.typography.labelLarge,
                color = if (granted) ext.success else MaterialTheme.colorScheme.error
            )
        }
    }
}

