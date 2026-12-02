package com.khoi.handlecontrol.ui.gestures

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.khoi.handlecontrol.core.action.ControlAction
import com.khoi.handlecontrol.core.app.ControlSettings
import com.khoi.handlecontrol.core.gesture.Gesture
import com.khoi.handlecontrol.service.HandControlAccessibilityService
import com.khoi.handlecontrol.ui.components.OfflinePrivacyBanner
import com.khoi.handlecontrol.ui.components.SectionGroupHeader
import com.khoi.handlecontrol.ui.components.gestureDisplayTitle
import com.khoi.handlecontrol.ui.components.gestureVectorIcon

private val NAVIGATION_GESTURES = listOf(
    Gesture.TWO_UP,
    Gesture.TWO_DOWN,
    Gesture.POINT_LEFT,
    Gesture.POINT_RIGHT,
    Gesture.THUMB_LEFT
)

private val INTERACTION_GESTURES = listOf(
    Gesture.THUMB_UP,
    Gesture.FIST
)

private val VOLUME_GESTURES = listOf(
    Gesture.POINT_UP,
    Gesture.POINT_DOWN
)

private val EXPERIMENTAL_SWIPES = listOf(
    Gesture.SWIPE_UP,
    Gesture.SWIPE_DOWN,
    Gesture.SWIPE_LEFT,
    Gesture.SWIPE_RIGHT
)

@Composable
fun GesturesScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { ControlSettings.init(context) }

    val settings by ControlSettings.gestureSettings.collectAsState()
    val accessibilityOn by HandControlAccessibilityService.isConnected.collectAsState()

    var editingGesture by remember { mutableStateOf<Gesture?>(null) }
    var showExperimentalSwipes by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "header_nav") {
            SectionGroupHeader(
                title = "Nhóm Điều hướng",
                countLabel = "${NAVIGATION_GESTURES.size} cử chỉ"
            )
        }
        items(NAVIGATION_GESTURES, key = { it.name }) { gesture ->
            GestureCardItem(
                gesture = gesture,
                enabled = gesture in settings.enabled,
                action = settings.mapping[gesture] ?: ControlAction.NONE,
                accessibilityOn = accessibilityOn,
                onEditAction = { editingGesture = gesture },
                onToggleEnabled = { ControlSettings.setGestureEnabled(gesture, it) }
            )
        }

        item(key = "header_interaction") {
            Spacer(Modifier.size(4.dp))
            SectionGroupHeader(
                title = "Nhóm Tương tác",
                countLabel = "${INTERACTION_GESTURES.size} cử chỉ"
            )
        }
        items(INTERACTION_GESTURES, key = { it.name }) { gesture ->
            GestureCardItem(
                gesture = gesture,
                enabled = gesture in settings.enabled,
                action = settings.mapping[gesture] ?: ControlAction.NONE,
                accessibilityOn = accessibilityOn,
                onEditAction = { editingGesture = gesture },
                onToggleEnabled = { ControlSettings.setGestureEnabled(gesture, it) }
            )
        }

        item(key = "header_volume") {
            Spacer(Modifier.size(4.dp))
            SectionGroupHeader(
                title = "Nhóm Âm lượng",
                countLabel = "${VOLUME_GESTURES.size} cử chỉ"
            )
        }
        items(VOLUME_GESTURES, key = { it.name }) { gesture ->
            GestureCardItem(
                gesture = gesture,
                enabled = gesture in settings.enabled,
                action = settings.mapping[gesture] ?: ControlAction.NONE,
                accessibilityOn = accessibilityOn,
                onEditAction = { editingGesture = gesture },
                onToggleEnabled = { ControlSettings.setGestureEnabled(gesture, it) }
            )
        }

        item(key = "experimental_toggle") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showExperimentalSwipes = !showExperimentalSwipes },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Cử chỉ vuốt động (Thử nghiệm)",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Mặc định tắt để tránh nhận nhầm khi di chuyển tay",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = if (showExperimentalSwipes) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (showExperimentalSwipes) "Thu gọn" else "Mở rộng",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (showExperimentalSwipes) {
            items(EXPERIMENTAL_SWIPES, key = { it.name }) { gesture ->
                GestureCardItem(
                    gesture = gesture,
                    enabled = gesture in settings.enabled,
                    action = settings.mapping[gesture] ?: ControlAction.NONE,
                    accessibilityOn = accessibilityOn,
                    onEditAction = { editingGesture = gesture },
                    onToggleEnabled = { ControlSettings.setGestureEnabled(gesture, it) }
                )
            }
        }

        item(key = "offline_banner") {
            Spacer(Modifier.size(4.dp))
            OfflinePrivacyBanner()
        }
    }

    editingGesture?.let { gesture ->
        ActionPickerDialog(
            gesture = gesture,
            current = settings.mapping[gesture] ?: ControlAction.NONE,
            onPick = { action ->
                ControlSettings.setAction(gesture, action)
                editingGesture = null
            },
            onDismiss = { editingGesture = null }
        )
    }
}

@Composable
private fun GestureCardItem(
    gesture: Gesture,
    enabled: Boolean,
    action: ControlAction,
    accessibilityOn: Boolean,
    onEditAction: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (enabled) MaterialTheme.colorScheme.surfaceContainerHigh
                        else MaterialTheme.colorScheme.surfaceContainerLowest
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = gestureVectorIcon(gesture),
                    contentDescription = null,
                    tint = if (enabled) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = enabled, onClickLabel = "Đổi hành động", onClick = onEditAction)
                    .padding(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = gestureDisplayTitle(gesture),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val subtitle = if (!enabled) "Đang tắt" else action.label
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (enabled) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (enabled) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                if (enabled && action.needsAccessibility && !accessibilityOn) {
                    Text(
                        text = "Cần bật Dịch vụ Trợ năng",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            Switch(
                checked = enabled,
                onCheckedChange = onToggleEnabled
            )
        }
    }
}

@Composable
private fun ActionPickerDialog(
    gesture: Gesture,
    current: ControlAction,
    onPick: (ControlAction) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy") }
        },
        title = { Text("Chọn hành động cho \"${gestureDisplayTitle(gesture)}\"") },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                items(ControlAction.entries, key = { it.name }) { action ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(
                                selected = action == current,
                                onClick = { onPick(action) },
                                role = Role.RadioButton
                            )
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = action == current, onClick = null)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(action.label, style = MaterialTheme.typography.bodyMedium)
                            if (!action.needsAccessibility && action != ControlAction.NONE) {
                                Text(
                                    text = "Hoạt động cả khi chưa bật Trợ năng",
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

