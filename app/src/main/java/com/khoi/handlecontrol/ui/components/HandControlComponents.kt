package com.khoi.handlecontrol.ui.components

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BackHand
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.PanToolAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsMma
import androidx.compose.material.icons.rounded.SwipeDown
import androidx.compose.material.icons.rounded.SwipeLeft
import androidx.compose.material.icons.rounded.SwipeRight
import androidx.compose.material.icons.rounded.SwipeUp
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.khoi.handlecontrol.core.gesture.Gesture
import com.khoi.handlecontrol.ui.theme.HandControlThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HandControlTopBar(
    subtitle: String,
    onOpenGuide: () -> Unit,
    modifier: Modifier = Modifier
) {
    TopAppBar(
        modifier = modifier,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground
        ),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BackHand,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Hand Control",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        actions = {
            FilledTonalIconButton(
                onClick = onOpenGuide,
                modifier = Modifier
                    .padding(end = 8.dp)
                    .size(48.dp),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.HelpOutline,
                    contentDescription = "Hướng dẫn và hiệu chuẩn"
                )
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuideTopBar(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    TopAppBar(
        modifier = modifier,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground
        ),
        navigationIcon = {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Quay lại"
                )
            }
        },
        title = {
            Text(
                text = "Hướng dẫn & Hiệu chuẩn",
                style = MaterialTheme.typography.titleMedium
            )
        }
    )
}

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    content: @Composable ColumnScope.() -> Unit
) {
    OutlinedCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

@Composable
fun StatusDotLabel(
    text: String,
    dotColor: Color,
    textColor: Color = dotColor,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = textColor
        )
    }
}

@Composable
fun SectionGroupHeader(
    title: String,
    countLabel: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(18.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.primary)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        Text(
            text = countLabel,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun OfflinePrivacyBanner(modifier: Modifier = Modifier) {
    val ext = HandControlThemeTokens.extended
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ext.successContainer)
            .border(1.dp, ext.success.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = Icons.Rounded.Shield,
            contentDescription = null,
            tint = ext.success,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(22.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "100% Offline — Không có quyền Internet",
                style = MaterialTheme.typography.titleSmall,
                color = ext.onSuccessContainer
            )
            Text(
                text = "AI xử lý hoàn toàn trên thiết bị, không lưu ảnh/video và không gửi bất kỳ dữ liệu nào ra bên ngoài.",
                style = MaterialTheme.typography.bodySmall,
                color = ext.onSuccessContainer.copy(alpha = 0.85f)
            )
        }
    }
}

/**
 * Prominent Disclosure dialog required by Google Play Accessibility API policy
 * before sending the user to Android Accessibility Settings.
 */
@Composable
fun AccessibilityDisclosureDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        icon = {
            Icon(
                imageVector = Icons.Rounded.AccessibilityNew,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Công bố quyền Dịch vụ Trợ năng",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Hand Control sử dụng Android AccessibilityService để thực hiện hai chức năng cốt lõi:",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "• Thực hiện thao tác vuốt, chạm và Quay lại (Back) theo cử chỉ tay của bạn.\n" +
                        "• Nhận biết ứng dụng đang mở để chỉ hoạt động trong các app bạn đã chọn.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Cam kết quyền riêng tư: Ứng dụng KHÔNG đọc nội dung màn hình, KHÔNG ghi nhận phím bấm, KHÔNG thu thập hay gửi dữ liệu cá nhân (APK không có quyền Internet).",
                    style = MaterialTheme.typography.bodySmall,
                    color = HandControlThemeTokens.extended.success,
                    fontWeight = FontWeight.Medium
                )
            }
        },
        confirmButton = {
            Button(onClick = onConfirm) {
                Text("Đồng ý & Mở Cài đặt")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy")
            }
        }
    )
}

@Composable
fun OemBatteryGuideDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        title = { Text("Hướng dẫn chống tắt ngầm (OEM)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Một số hãng Android tự tắt dịch vụ chạy nền để tiết kiệm pin. Hãy thực hiện các bước sau cho Hand Control:",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "• Xiaomi / POCO / Redmi: Vào Thông tin ứng dụng → Tiết kiệm pin → chọn \"Không hạn chế\". Mở đa nhiệm và nhấn giữ thẻ Hand Control để khóa (ghim).\n" +
                        "• Samsung: Thông tin ứng dụng → Pin → chọn \"Không hạn chế\".\n" +
                        "• OPPO / Realme / Vivo: Cho phép tự khởi chạy và tắt tối ưu hóa pin nền cho Hand Control.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Đã hiểu") }
        }
    )
}

/**
 * Vector illustration of a 21-landmark hand skeleton inside a viewfinder reticle.
 * Glows brighter when a hand is actively detected.
 */
@Composable
fun HandSkeletonIllustration(
    handDetected: Boolean,
    modifier: Modifier = Modifier
) {
    val activeAlpha by animateFloatAsState(
        targetValue = if (handDetected) 1f else 0.55f,
        label = "handSkeletonAlpha"
    )
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val frameColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val corner = 20.dp.toPx()
        val inset = 18.dp.toPx()
        val stroke = 2.dp.toPx()

        // Four viewfinder corner brackets
        val corners = listOf(
            Offset(inset, inset) to Offset(inset + corner, inset),
            Offset(inset, inset) to Offset(inset, inset + corner),
            Offset(w - inset, inset) to Offset(w - inset - corner, inset),
            Offset(w - inset, inset) to Offset(w - inset, inset + corner),
            Offset(inset, h - inset) to Offset(inset + corner, h - inset),
            Offset(inset, h - inset) to Offset(inset, h - inset - corner),
            Offset(w - inset, h - inset) to Offset(w - inset - corner, h - inset),
            Offset(w - inset, h - inset) to Offset(w - inset, h - inset - corner)
        )
        corners.forEach { (a, b) ->
            drawLine(color = frameColor, start = a, end = b, strokeWidth = stroke, cap = StrokeCap.Round)
        }

        // Stylized 21-point open hand coordinates normalized to [0..1]
        val pts = listOf(
            Offset(0.50f, 0.84f), // 0 wrist
            Offset(0.41f, 0.74f), Offset(0.34f, 0.63f), Offset(0.28f, 0.54f), Offset(0.24f, 0.46f), // thumb
            Offset(0.42f, 0.55f), Offset(0.39f, 0.41f), Offset(0.37f, 0.30f), Offset(0.35f, 0.21f), // index
            Offset(0.50f, 0.52f), Offset(0.50f, 0.37f), Offset(0.50f, 0.25f), Offset(0.50f, 0.16f), // middle
            Offset(0.58f, 0.55f), Offset(0.60f, 0.41f), Offset(0.62f, 0.30f), Offset(0.64f, 0.21f), // ring
            Offset(0.65f, 0.60f), Offset(0.70f, 0.49f), Offset(0.73f, 0.41f), Offset(0.76f, 0.33f)  // pinky
        ).map { Offset(it.x * w, it.y * h) }

        val bones = listOf(
            0 to 1, 1 to 2, 2 to 3, 3 to 4,
            0 to 5, 5 to 6, 6 to 7, 7 to 8,
            0 to 9, 9 to 10, 10 to 11, 11 to 12,
            0 to 13, 13 to 14, 14 to 15, 15 to 16,
            0 to 17, 17 to 18, 18 to 19, 19 to 20,
            5 to 9, 9 to 13, 13 to 17
        )

        val lineColor = primary.copy(alpha = activeAlpha * 0.85f)
        bones.forEach { (a, b) ->
            drawLine(
                color = lineColor,
                start = pts[a],
                end = pts[b],
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        val tips = setOf(4, 8, 12, 16, 20)
        pts.forEachIndexed { idx, p ->
            drawCircle(
                color = (if (idx in tips) secondary else primary).copy(alpha = activeAlpha),
                radius = if (idx in tips) 4.5.dp.toPx() else 3.2.dp.toPx(),
                center = p
            )
        }
    }
}

fun gestureVectorIcon(gesture: Gesture): ImageVector = when (gesture) {
    Gesture.TWO_UP -> Icons.Rounded.ArrowUpward
    Gesture.TWO_DOWN -> Icons.Rounded.ArrowDownward
    Gesture.POINT_LEFT -> Icons.AutoMirrored.Rounded.ArrowBack
    Gesture.POINT_RIGHT -> Icons.AutoMirrored.Rounded.ArrowForward
    Gesture.THUMB_LEFT -> Icons.AutoMirrored.Rounded.Undo
    Gesture.THUMB_UP -> Icons.Rounded.ThumbUp
    Gesture.FIST -> Icons.Rounded.SportsMma
    Gesture.POINT_UP -> Icons.Rounded.VolumeUp
    Gesture.POINT_DOWN -> Icons.Rounded.VolumeDown
    Gesture.SWIPE_UP -> Icons.Rounded.SwipeUp
    Gesture.SWIPE_DOWN -> Icons.Rounded.SwipeDown
    Gesture.SWIPE_LEFT -> Icons.Rounded.SwipeLeft
    Gesture.SWIPE_RIGHT -> Icons.Rounded.SwipeRight
}

fun gestureDisplayTitle(gesture: Gesture): String = when (gesture) {
    Gesture.TWO_UP -> "2 ngón lên"
    Gesture.TWO_DOWN -> "2 ngón xuống"
    Gesture.POINT_LEFT -> "Ngón trỏ trái"
    Gesture.POINT_RIGHT -> "Ngón trỏ phải"
    Gesture.THUMB_LEFT -> "Ngón cái sang trái"
    Gesture.THUMB_UP -> "Like"
    Gesture.FIST -> "Nắm tay"
    Gesture.POINT_UP -> "Chỉ lên (Point Up)"
    Gesture.POINT_DOWN -> "Chỉ xuống (Point Down)"
    else -> gesture.label
}

fun isPermissionGranted(context: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

fun openAccessibilitySettings(context: Context) {
    context.startActivity(
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}

fun openAppSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null)
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}

