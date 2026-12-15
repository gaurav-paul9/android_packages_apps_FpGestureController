package com.rmx1971.fpgesture

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rmx1971.fpgesture.ui.MainViewModel
import com.rmx1971.fpgesture.ui.screens.AppRulesScreen
import com.rmx1971.fpgesture.ui.screens.GesturesScreen
import com.rmx1971.fpgesture.ui.screens.SettingsScreen
import com.rmx1971.fpgesture.ui.theme.FpGestureTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FpGestureTheme {
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                val runtimeStatus by viewModel.runtimeStatus.collectAsStateWithLifecycle()
                val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
                var selectedTab by remember { mutableIntStateOf(0) }

                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = { Text("Fingerprint Gestures") },
                            navigationIcon = {
                                IconButton(onClick = { finish() }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                        contentDescription = "Back",
                                    )
                                }
                            },
                        )
                    },
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                icon = { Icon(Icons.Outlined.Fingerprint, contentDescription = null) },
                                label = { Text("Gestures") },
                            )
                            NavigationBarItem(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                icon = { Icon(Icons.Outlined.Apps, contentDescription = null) },
                                label = { Text("App Rules") },
                            )
                            NavigationBarItem(
                                selected = selectedTab == 2,
                                onClick = { selectedTab = 2 },
                                icon = { Icon(Icons.Outlined.Tune, contentDescription = null) },
                                label = { Text("Settings") },
                            )
                        }
                    },
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        when (selectedTab) {
                            0 -> GesturesScreen(
                                settings = settings,
                                status = runtimeStatus,
                                installedApps = installedApps,
                                onToggleMaster = viewModel::setMasterEnabled,
                                onToggleSingleTap = viewModel::setSingleTapEnabled,
                                onBindAction = viewModel::setContextAction,
                            )
                            1 -> AppRulesScreen(
                                settings = settings,
                                installedApps = installedApps,
                                onSaveRule = viewModel::addOrUpdateAppOverride,
                                onDeleteRule = viewModel::removeAppOverride,
                            )
                            2 -> SettingsScreen(
                                settings = settings,
                                onToggleVibrate = viewModel::setVibrateOnTrigger,
                                onTogglePauseBio = viewModel::setPauseDuringBiometric,
                                onToggleKeepAlive = viewModel::setKeepAliveNotification,
                                onUpdateTiming = viewModel::updateTiming,
                                onUpdateInputSource = viewModel::updateInputSource,
                                onResetDefaults = viewModel::resetDefaults,
                            )
                        }
                    }
                }
            }
        }
    }
}
