package com.lcs.shiftbell.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Loop
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lcs.shiftbell.ui.theme.Palette
import com.lcs.shiftbell.ui.theme.ShiftBellTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ShiftBellTheme {
                AppRoot(vm)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 从系统设置或 Shizuku 授权页返回时，除了刷新界面，也重排闹钟并校正一次。
        // 这样即使后台期间系统吞过闹钟，打开应用就能自愈。
        vm.onAppForeground()
    }
}

private enum class Tab(val label: String, val icon: ImageVector) {
    CALENDAR("排班", Icons.Outlined.CalendarMonth),
    ROTATION("轮班", Icons.Outlined.Loop),
    SETTINGS("设置", Icons.Outlined.Tune)
}

@Composable
private fun AppRoot(vm: MainViewModel) {
    var current by remember { mutableIntStateOf(0) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            vm.tick()
        }
    }

    LaunchedEffect(vm.toast) {
        vm.toast?.let { msg ->
            snackbar.showSnackbar(msg)
            vm.consumeToast()
        }
    }

    Scaffold(
        containerColor = Palette.Ink,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Surface(
                color = Palette.Surface,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                border = BorderStroke(1.dp, Palette.SurfaceLine)
            ) {
                NavigationBar(containerColor = Color.Transparent, tonalElevation = 0.dp) {
                    Tab.entries.forEachIndexed { index, tab ->
                        NavigationBarItem(
                            selected = current == index,
                            onClick = { current = index },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, fontSize = 12.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Palette.Amber,
                                selectedTextColor = Palette.Amber,
                                unselectedIconColor = Palette.TextFaint,
                                unselectedTextColor = Palette.TextFaint,
                                indicatorColor = Palette.Amber.copy(alpha = 0.20f)
                            )
                        )
                    }
                }
            }
        }
    ) { inner ->
        Box(
            Modifier
                .fillMaxSize()
                .background(Palette.Ink)
                .padding(inner)
        ) {
            when (Tab.entries[current]) {
                Tab.CALENDAR -> CalendarPage(vm)
                Tab.ROTATION -> RotationPage(vm)
                Tab.SETTINGS -> SettingsPage(vm)
            }
        }
    }
}
