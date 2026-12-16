package com.lcs.shiftbell.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Loop
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.lcs.shiftbell.ui.theme.Palette
import com.lcs.shiftbell.ui.theme.ShiftBellTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Manga 纸张是固定浅色，系统处于深色模式时也强制用深色状态栏图标
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = true
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = true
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
            MangaBottomBar(
                selectedIndex = current,
                onSelect = { current = it }
            )
        }
    ) { inner ->
        Box(
            Modifier
                .fillMaxSize()
                .background(Palette.Ink)
                .paperTexture()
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

/**
 * 对齐截图里的 Komi/Manga 底栏：
 * 纸面板背景、无圆角；选中项是带黑框与硬阴影的红色方块，图标变白，未选中为墨色线性图标。
 */
@Composable
private fun MangaBottomBar(selectedIndex: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Palette.Surface)
            .navigationBarsPadding()
            .height(66.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Tab.entries.forEachIndexed { index, tab ->
            val selected = selectedIndex == index
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable { onSelect(index) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    Modifier
                        .size(width = 48.dp, height = 30.dp)
                        .then(
                            if (selected) {
                                Modifier
                                    .hardShadow(2.dp)
                                    .background(Palette.Amber)
                                    .border(2.5.dp, Palette.SurfaceLine)
                            } else {
                                Modifier
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        modifier = Modifier.size(20.dp),
                        tint = if (selected) Palette.OnAccent else Palette.TextPrimary
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) Palette.TextPrimary else Palette.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}
