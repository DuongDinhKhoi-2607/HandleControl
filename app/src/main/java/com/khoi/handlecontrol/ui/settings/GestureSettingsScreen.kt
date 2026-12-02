package com.khoi.handlecontrol.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khoi.handlecontrol.core.action.ControlAction
import com.khoi.handlecontrol.core.app.ControlSettings
import com.khoi.handlecontrol.core.app.GestureSettings
import com.khoi.handlecontrol.core.gesture.Gesture
import com.khoi.handlecontrol.core.gesture.Sensitivity
import com.khoi.handlecontrol.service.HandControlAccessibilityService

/** Choices offered for "turn off after N minutes without a hand" (0 = never). */
private val AUTO_STOP_CHOICES = listOf(5, 10, 15, 30, 0)

/**
 * Gesture settings: sensitivity, auto stop, which gestures are on and what each one does.
 * Every change is saved at once and applied live by the running service.
 */
@Composable
fun GestureSettingsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { ControlSettings.init(context) }

    val settings by ControlSettings.gestureSettings.collectAsState()
    val autoStopMinutes by ControlSettings.autoStopMinutes.collectAsState()
    val accessibilityOn by HandControlAccessibilityService.isConnected.collectAsState()

    var editing by remember { mutableStateOf<Gesture?>(null) }
    var confirmReset by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Cài đặt cử chỉ", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            "Thay đổi được lưu và áp dụng ngay, không cần tắt / bật lại điều khiển.",
            fontSize = 12.sp,
            color = Color.DarkGray
        )

        SettingsCard {
            SectionTitle("Độ nhạy")
            SensitivitySelector(settings.sensitivity, ControlSettings::setSensitivity)
            Hint(sensitivityHint(settings.sensitivity))
        }

        SettingsCard {
            SectionTitle("Tự tắt khi không thấy tay")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AUTO_STOP_CHOICES.forEach { minutes ->
                    FilterChip(
                        selected = autoStopMinutes == minutes,
                        onClick = { ControlSettings.setAutoStopMinutes(minutes) },
                        label = { Text(if (minutes == 0) "Không tự tắt" else "$minutes phút") }
                    )
                }
            }
            Hint(
                if (autoStopMinutes == 0) "Camera chạy đến khi bạn bấm TURN OFF: tốn pin hơn nếu quên tắt."
                else "Không thấy tay trong $autoStopMinutes phút (lúc màn hình đang mở) thì tự tắt camera để tiết kiệm pin."
            )
        }

        SettingsCard {
            SectionTitle("Cử chỉ giữ yên")
            Hint("Giữ yên tư thế khoảng nửa giây. Nhấn vào hành động để đổi.")
            GestureRows(
                gestures = Gesture.entries.filter { it.isStatic },
                settings = settings,
                accessibilityOn = accessibilityOn,
                onEdit = { editing = it }
            )
        }

        SettingsCard {
            SectionTitle("Cử chỉ vuốt (thử nghiệm)")
            Hint("Vuốt nhanh cả bàn tay. Dễ nhận nhầm hơn cử chỉ giữ yên nên mặc định tắt.")
            GestureRows(
                gestures = Gesture.entries.filter { !it.isStatic },
                settings = settings,
                accessibilityOn = accessibilityOn,
                onEdit = { editing = it }
            )
        }

        OutlinedButton(onClick = { confirmReset = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Khôi phục cài đặt cử chỉ mặc định")
        }
    }

    editing?.let { gesture ->
        ActionPickerDialog(
            gesture = gesture,
            current = settings.mapping[gesture] ?: ControlAction.NONE,
            onPick = { action ->
                ControlSettings.setAction(gesture, action)
                editing = null
            },
            onDismiss = { editing = null }
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Khôi phục mặc định?") },
            text = { Text("Bảng hành động, các cử chỉ đang bật và độ nhạy sẽ về như lúc mới cài. Thời gian tự tắt giữ nguyên.") },
            confirmButton = {
                TextButton(onClick = {
                    ControlSettings.resetGestureSettings()
                    confirmReset = false
                }) { Text("Khôi phục") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Hủy") } }
        )
    }
}

@Composable
private fun SensitivitySelector(selected: Sensitivity, onSelect: (Sensitivity) -> Unit) {
    val options = Sensitivity.entries
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == selected,
                onClick = { onSelect(option) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size)
            ) { Text(option.label) }
        }
    }
}

private fun sensitivityHint(sensitivity: Sensitivity) = when (sensitivity) {
    Sensitivity.LOW -> "Phải giữ lâu và vuốt mạnh hơn. Ít nhận nhầm, nhưng phản hồi chậm hơn."
    Sensitivity.MEDIUM -> "Cân bằng giữa phản hồi nhanh và ít nhận nhầm (khuyên dùng)."
    Sensitivity.HIGH -> "Giữ ngắn hơn, vuốt nhẹ hơn. Phản hồi nhanh nhưng dễ nhận nhầm hơn."
}

@Composable
private fun GestureRows(
    gestures: List<Gesture>,
    settings: GestureSettings,
    accessibilityOn: Boolean,
    onEdit: (Gesture) -> Unit
) {
    gestures.forEachIndexed { index, gesture ->
        if (index > 0) HorizontalDivider(color = Color(0xFFE0E0E0))
        GestureRow(
            gesture = gesture,
            enabled = gesture in settings.enabled,
            action = settings.mapping[gesture] ?: ControlAction.NONE,
            accessibilityOn = accessibilityOn,
            onEdit = { onEdit(gesture) }
        )
    }
}

@Composable
private fun GestureRow(
    gesture: Gesture,
    enabled: Boolean,
    action: ControlAction,
    accessibilityOn: Boolean,
    onEdit: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            Modifier
                .weight(1f)
                .clickable(enabled = enabled, onClickLabel = "Đổi hành động", onClick = onEdit)
                .padding(vertical = 4.dp)
        ) {
            Text(
                gesture.label,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) Color.Unspecified else Color.Gray
            )
            val (text, color) = when {
                !enabled -> "Đang tắt" to Color.Gray
                action == ControlAction.NONE -> "→ Không làm gì (nhấn để chọn)" to Color(0xFFE65100)
                else -> "→ ${action.label}" to Color(0xFF1565C0)
            }
            Text(text, fontSize = 13.sp, color = color)
            if (enabled && action.needsAccessibility && !accessibilityOn) {
                Text("Cần bật Accessibility", fontSize = 11.sp, color = Color(0xFFB71C1C))
            }
        }
        Switch(
            checked = enabled,
            onCheckedChange = { ControlSettings.setGestureEnabled(gesture, it) }
        )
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
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } },
        title = { Text(gesture.label) },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(ControlAction.entries) { action ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = action == current,
                                onClick = { onPick(action) },
                                role = Role.RadioButton
                            )
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = action == current, onClick = null)
                        Column(Modifier.padding(start = 8.dp)) {
                            Text(action.label, fontSize = 14.sp)
                            if (!action.needsAccessibility && action != ControlAction.NONE) {
                                Text("Chạy được cả khi chưa bật Accessibility", fontSize = 11.sp, color = Color.Gray)
                            }
                        }
                    }
                }
            }
        }
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFFF5F5F5), RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) { content() }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun Hint(text: String) {
    Text(text, fontSize = 12.sp, color = Color.DarkGray)
}
