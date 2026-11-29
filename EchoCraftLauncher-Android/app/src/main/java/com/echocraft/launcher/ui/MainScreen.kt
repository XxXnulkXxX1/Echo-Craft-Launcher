package com.echocraft.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.echocraft.launcher.ui.screens.AboutScreen
import com.echocraft.launcher.ui.screens.ContentScreen
import com.echocraft.launcher.ui.screens.DownloadScreen
import com.echocraft.launcher.ui.screens.GameScreen
import com.echocraft.launcher.ui.screens.SettingsScreen
import com.echocraft.launcher.ui.sheets.AccountSheet
import com.echocraft.launcher.ui.sheets.InstallSheet
import com.echocraft.launcher.ui.sheets.LaunchSheet
import com.echocraft.launcher.ui.sheets.MsLoginSheet
import com.echocraft.launcher.ui.theme.EchoBg
import com.echocraft.launcher.ui.theme.EchoBgElevated
import com.echocraft.launcher.ui.theme.EchoPrimary
import com.echocraft.launcher.ui.theme.EchoTextDim

enum class EchoTab(val label: String, val icon: ImageVector) {
    GAMES("游戏", Icons.Filled.SportsEsports),
    DOWNLOAD("下载", Icons.Filled.CloudDownload),
    CONTENT("内容", Icons.Filled.Folder),
    SETTINGS("设置", Icons.Filled.Settings),
    ABOUT("关于", Icons.Filled.Info),
}

/**
 * 应用根布局：左侧竖向导航栏 + 右侧内容区（FCL 的经典布局，横竖屏都成立）。
 */
@Composable
fun EchoCraftRoot(vm: LauncherViewModel) {
    var tab by remember { mutableStateOf(EchoTab.GAMES) }
    var showAccounts by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val message by vm.message.collectAsStateWithLifecycle()
    val installState by vm.installState.collectAsStateWithLifecycle()
    val launchState by vm.launchState.collectAsStateWithLifecycle()
    val msLoginState by vm.msLogin.collectAsStateWithLifecycle()

    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearMessage()
        }
    }

    Box(Modifier.fillMaxSize().background(EchoBg)) {
        Row(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            EchoRail(selected = tab, onSelect = { tab = it })
            Box(Modifier.weight(1f).fillMaxHeight()) {
                when (tab) {
                    EchoTab.GAMES -> GameScreen(
                        vm = vm,
                        onOpenAccounts = { showAccounts = true },
                        onGoDownload = { tab = EchoTab.DOWNLOAD },
                        onGoSettings = { tab = EchoTab.SETTINGS },
                    )

                    EchoTab.DOWNLOAD -> DownloadScreen(vm) { tab = EchoTab.GAMES }
                    EchoTab.CONTENT -> ContentScreen(vm)
                    EchoTab.SETTINGS -> SettingsScreen(vm)
                    EchoTab.ABOUT -> AboutScreen()
                }
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
        )
    }

    installState?.let { state ->
        InstallSheet(state = state, onCancel = vm::cancelInstall, onDismiss = vm::dismissInstall)
    }

    launchState?.let { state ->
        LaunchSheet(state = state, onDismiss = vm::dismissLaunch)
    }

    if (showAccounts) {
        AccountSheet(vm = vm, onDismiss = { showAccounts = false })
    }

    msLoginState?.let { state ->
        MsLoginSheet(state = state, onCancel = vm::cancelMsLogin)
    }
}

@Composable
private fun EchoRail(selected: EchoTab, onSelect: (EchoTab) -> Unit) {
    Column(
        modifier = Modifier
            .width(74.dp)
            .fillMaxHeight()
            .background(EchoBgElevated)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(EchoPrimary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Text("EC", color = EchoPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
        Spacer(Modifier.height(10.dp))
        EchoTab.entries.forEach { item ->
            RailItem(tab = item, selected = item == selected, onClick = { onSelect(item) })
        }
        Spacer(Modifier.weight(1f))
        Text(
            "v1.0.0",
            style = MaterialTheme.typography.labelSmall,
            color = EchoTextDim.copy(alpha = 0.55f),
        )
    }
}

@Composable
private fun RailItem(tab: EchoTab, selected: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) Color(0xFF1B2531) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = tab.icon,
            contentDescription = tab.label,
            tint = if (selected) EchoPrimary else EchoTextDim,
            modifier = Modifier.size(21.dp),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            tab.label,
            fontSize = 10.sp,
            color = if (selected) EchoPrimary else EchoTextDim,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}
