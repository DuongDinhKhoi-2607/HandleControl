package com.khoi.handlecontrol

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BackHand
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.khoi.handlecontrol.core.app.ControlSettings
import com.khoi.handlecontrol.core.app.OwnAppVisibility
import com.khoi.handlecontrol.ui.components.GuideTopBar
import com.khoi.handlecontrol.ui.components.HandControlTopBar
import com.khoi.handlecontrol.ui.gestures.GesturesScreen
import com.khoi.handlecontrol.ui.guide.GuideCalibrationScreen
import com.khoi.handlecontrol.ui.home.HomeScreen
import com.khoi.handlecontrol.ui.settings.SettingsScreen
import com.khoi.handlecontrol.ui.theme.HandleControlTheme

private enum class MainTab(val label: String, val icon: ImageVector) {
    HOME("Trang chủ", Icons.Rounded.Home),
    GESTURES("Cử chỉ", Icons.Rounded.BackHand),
    SETTINGS("Cài đặt", Icons.Rounded.Tune)
}

class MainActivity : ComponentActivity() {
    // Hand Control's own screen in front = test mode: gestures are recognised but not executed.
    override fun onResume() {
        super.onResume()
        OwnAppVisibility.set(true)
    }

    override fun onPause() {
        OwnAppVisibility.set(false)
        super.onPause()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ControlSettings.init(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            HandleControlTheme {
                var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
                var showGuide by rememberSaveable { mutableStateOf(false) }

                BackHandler(enabled = showGuide) {
                    showGuide = false
                }

                val currentTab = MainTab.entries[selectedTabIndex]

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background,
                    topBar = {
                        if (showGuide) {
                            GuideTopBar(onBack = { showGuide = false })
                        } else {
                            HandControlTopBar(
                                subtitle = currentTab.label,
                                onOpenGuide = { showGuide = true }
                            )
                        }
                    },
                    bottomBar = {
                        if (!showGuide) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ) {
                                MainTab.entries.forEachIndexed { index, tab ->
                                    NavigationBarItem(
                                        selected = selectedTabIndex == index,
                                        onClick = { selectedTabIndex = index },
                                        icon = {
                                            Icon(
                                                imageVector = tab.icon,
                                                contentDescription = null
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    val contentModifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)

                    if (showGuide) {
                        GuideCalibrationScreen(
                            onFinish = { showGuide = false },
                            modifier = contentModifier
                        )
                    } else {
                        when (currentTab) {
                            MainTab.HOME -> HomeScreen(
                                onOpenGuide = { showGuide = true },
                                modifier = contentModifier
                            )
                            MainTab.GESTURES -> GesturesScreen(modifier = contentModifier)
                            MainTab.SETTINGS -> SettingsScreen(modifier = contentModifier)
                        }
                    }
                }
            }
        }
    }
}
