package com.echocraft.launcher.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.echocraft.launcher.domain.model.DownloadSourceSetting
import com.echocraft.launcher.domain.model.GameRenderer
import com.echocraft.launcher.ui.LauncherViewModel
import com.echocraft.launcher.ui.components.EchoCard
import com.echocraft.launcher.ui.components.EchoPill
import com.echocraft.launcher.ui.components.EchoTag
import com.echocraft.launcher.ui.theme.EchoPrimary
import com.echocraft.launcher.ui.theme.EchoSecondary
import com.echocraft.launcher.ui.theme.EchoSurface
import com.echocraft.launcher.ui.theme.EchoSurfaceHigh
import com.echocraft.launcher.ui.theme.EchoText
import com.echocraft.launcher.ui.theme.EchoTextDim
import com.echocraft.launcher.ui.theme.EchoWarn

/**
 * 设置页。分组与 FCL 的“全局游戏设置 / 启动器设置”保持一致，
 * 但把每一项都做成即时生效（写入 SharedPreferences）。
 */
@Composable
fun SettingsScreen(vm: LauncherViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val runtimes by vm.runtimes.collectAsStateWithLifecycle()
    val storagePath by vm.storagePath.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var rendererMenu by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text("设置", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = EchoText)
        Spacer(Modifier.height(3.dp))
        Text(
            "全局游戏设置 · 启动器设置",
            style = MaterialTheme.typography.bodySmall,
            color = EchoTextDim,
        )

        Spacer(Modifier.height(14.dp))

        // Java 运行时
        EchoCard {
            SettingHeader(Icons.Filled.Tune, "Java 运行时", "游戏使用哪一份 JRE 启动")
            Spacer(Modifier.height(10.dp))
            SwitchRow(
                title = "自动选择",
                subtitle = "按版本要求（Java 8 / 17 / 21）自动匹配已安装运行时",
                checked = settings.autoSelectJava,
                onCheckedChange = { checked ->
                    vm.updateSettings { it.copy(autoSelectJava = checked) }
                },
            )
            HorizontalDivider(color = Color(0xFF232C3B), modifier = Modifier.padding(vertical = 8.dp))
            if (runtimes.isEmpty()) {
                Text(
                    "还没有发现任何 Java 运行时。把 JRE 解压到 ${storagePath}/runtime/<名称>/ 下即可被识别。",
                    fontSize = 11.sp,
                    color = EchoWarn,
                    lineHeight = 16.sp,
                )
            } else {
                runtimes.forEach { runtime ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(runtime.displayName, fontSize = 13.sp, color = EchoText)
                            Text(
                                runtime.path,
                                fontSize = 10.sp,
                                color = EchoTextDim,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (settings.javaPath == runtime.path || settings.javaPath.isBlank()) {
                            EchoTag(
                                text = if (settings.javaPath == runtime.path) "已选用" else "可用",
                                color = EchoPrimary,
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        EchoPill(text = "指定", selected = false, onClick = {
                            vm.updateSettings { it.copy(javaPath = runtime.path, autoSelectJava = false) }
                        })
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // 微软账户
        EchoCard {
            SettingHeader(Icons.Filled.Person, "微软账户", "正版登录需要自备 Azure 应用 ID")
            Spacer(Modifier.height(8.dp))
            Text(
                "在 Azure 门户注册一个「移动和桌面应用」，开启公共客户端流，把应用(客户端) ID 填进来，" +
                    "之后账户面板里的微软登录就能走设备码流程。",
                fontSize = 10.sp,
                color = EchoTextDim,
                lineHeight = 15.sp,
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = settings.msClientId,
                onValueChange = { text ->
                    vm.updateSettings { it.copy(msClientId = text.trim()) }
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall,
                label = { Text("Client ID", fontSize = 11.sp) },
                placeholder = { Text("00000000-0000-0000-0000-000000000000", fontSize = 11.sp) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = EchoPrimary,
                    unfocusedBorderColor = EchoSurfaceHigh,
                    focusedContainerColor = EchoSurface,
                    unfocusedContainerColor = EchoSurface,
                    cursorColor = EchoPrimary,
                    focusedTextColor = EchoText,
                    unfocusedTextColor = EchoText,
                ),
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EchoPill(
                    text = if (settings.msClientId.isBlank()) "去 Azure 注册" else "重新登录",
                    selected = settings.msClientId.isNotBlank(),
                    onClick = {
                        if (settings.msClientId.isBlank()) {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse("https://portal.azure.com/#view/Microsoft_AAD_RegisteredApps/ApplicationsListBlade"),
                                    ),
                                )
                            }
                        } else {
                            vm.startMicrosoftLogin()
                        }
                    },
                )
                if (settings.msClientId.isNotBlank()) {
                    EchoPill(
                        text = "清除",
                        selected = false,
                        onClick = { vm.updateSettings { it.copy(msClientId = "") } },
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // 内存
        EchoCard {
            SettingHeader(Icons.Filled.Memory, "游戏内存", "分配过多会导致系统杀进程")
            Spacer(Modifier.height(10.dp))
            SwitchRow(
                title = "自动分配",
                subtitle = "根据设备可用内存取一半，最高 4 GB",
                checked = settings.autoMemory,
                onCheckedChange = { checked -> vm.updateSettings { it.copy(autoMemory = checked) } },
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${settings.globalMemoryMb} MB",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = EchoPrimary,
                )
                Spacer(Modifier.width(12.dp))
                Slider(
                    value = settings.globalMemoryMb.toFloat(),
                    onValueChange = { value ->
                        vm.updateSettings { it.copy(globalMemoryMb = (value / 256).toInt() * 256) }
                    },
                    valueRange = 1024f..8192f,
                    enabled = !settings.autoMemory,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = EchoPrimary,
                        activeTrackColor = EchoPrimary,
                        inactiveTrackColor = EchoSurfaceHigh,
                        disabledThumbColor = EchoTextDim,
                        disabledActiveTrackColor = EchoTextDim,
                    ),
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // 显示与启动
        EchoCard {
            SettingHeader(Icons.Filled.Security, "渲染与启动", "决定游戏如何调用 GPU")
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("渲染器", fontSize = 13.sp, color = EchoText)
                    Text(settings.renderer.description, fontSize = 10.sp, color = EchoTextDim)
                }
                Box {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EchoSurfaceHigh,
                        onClick = { rendererMenu = true },
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(settings.renderer.label, fontSize = 12.sp, color = EchoSecondary)
                        }
                    }
                    DropdownMenu(expanded = rendererMenu, onDismissRequest = { rendererMenu = false }) {
                        GameRenderer.entries.forEach { renderer ->
                            DropdownMenuItem(
                                text = { Text("${renderer.label} · ${renderer.description}") },
                                onClick = {
                                    vm.updateSettings { it.copy(renderer = renderer) }
                                    rendererMenu = false
                                },
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = Color(0xFF232C3B), modifier = Modifier.padding(vertical = 8.dp))
            SwitchRow(
                title = "全屏启动",
                subtitle = "进入游戏后直接全屏，省掉一次点击",
                checked = settings.fullscreen,
                onCheckedChange = { checked -> vm.updateSettings { it.copy(fullscreen = checked) } },
            )
            HorizontalDivider(color = Color(0xFF232C3B), modifier = Modifier.padding(vertical = 8.dp))
            SwitchRow(
                title = "版本隔离",
                subtitle = "每个版本的存档、模组、配置互相独立（推荐）",
                checked = settings.isolatedGameDir,
                onCheckedChange = { checked -> vm.updateSettings { it.copy(isolatedGameDir = checked) } },
            )
        }

        Spacer(Modifier.height(10.dp))

        // 存储
        EchoCard {
            SettingHeader(Icons.Filled.Folder, "存储", "游戏文件、存档与日志所在位置")
            Spacer(Modifier.height(8.dp))
            Text(
                storagePath,
                fontSize = 11.sp,
                color = EchoTextDim,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EchoPill(
                    text = "使用默认目录",
                    selected = settings.gameDir.isBlank(),
                    onClick = { vm.updateSettings { it.copy(gameDir = "") } },
                )
                EchoPill(
                    text = if (hasAllFilesAccess()) "存储权限已授予" else "授予存储权限",
                    selected = hasAllFilesAccess(),
                    onClick = {
                        if (!hasAllFilesAccess()) {
                            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                Intent(
                                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                    Uri.parse("package:${context.packageName}"),
                                )
                            } else {
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                            }
                            runCatching { context.startActivity(intent) }
                                .onFailure { vm.setMessage("无法打开系统设置，请手动授予存储权限") }
                        }
                    },
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // 下载
        EchoCard {
            SettingHeader(Icons.Filled.Tune, "下载", "安装版本时的网络与校验策略")
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("下载源", fontSize = 13.sp, color = EchoText)
                    Text(
                        if (settings.downloadSource == DownloadSourceSetting.BMCLAPI) "BMCLAPI 镜像，国内速度更好"
                        else "Mojang 官方源，海外网络更稳",
                        fontSize = 10.sp,
                        color = EchoTextDim,
                    )
                }
                EchoPill(
                    text = "切换",
                    selected = false,
                    onClick = {
                        vm.updateSettings {
                            it.copy(
                                downloadSource = if (it.downloadSource == DownloadSourceSetting.BMCLAPI)
                                    DownloadSourceSetting.OFFICIAL else DownloadSourceSetting.BMCLAPI,
                            )
                        }
                    },
                )
            }
            HorizontalDivider(color = Color(0xFF232C3B), modifier = Modifier.padding(vertical = 8.dp))
            SwitchRow(
                title = "下载完整资源文件",
                subtitle = "声音、语言等资源；关闭后只装索引，进游戏可能无声",
                checked = settings.downloadAssets,
                onCheckedChange = { checked -> vm.updateSettings { it.copy(downloadAssets = checked) } },
            )
            HorizontalDivider(color = Color(0xFF232C3B), modifier = Modifier.padding(vertical = 8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("并发下载数", fontSize = 13.sp, color = EchoText)
                    Text("手机网络建议 4~8", fontSize = 10.sp, color = EchoTextDim)
                }
                Text(
                    "${settings.maxConcurrentDownloads}",
                    fontSize = 13.sp,
                    color = EchoPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(8.dp))
                Slider(
                    value = settings.maxConcurrentDownloads.toFloat(),
                    onValueChange = { value ->
                        vm.updateSettings { it.copy(maxConcurrentDownloads = value.toInt().coerceIn(1, 16)) }
                    },
                    valueRange = 1f..16f,
                    steps = 14,
                    modifier = Modifier.width(130.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = EchoPrimary,
                        activeTrackColor = EchoPrimary,
                        inactiveTrackColor = EchoSurfaceHigh,
                    ),
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // 后端状态
        EchoCard {
            SettingHeader(Icons.Filled.Security, "运行后端", "让 Java 版在安卓上真正跑起来的部分")
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                EchoTag(
                    text = vm.backendName(),
                    color = if (vm.backendAvailable()) EchoPrimary else EchoWarn,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (vm.backendAvailable()) "已就绪，可直接启动游戏" else "未安装，仅能完成安装与命令构建",
                    fontSize = 11.sp,
                    color = EchoTextDim,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "EchoCraft 把 JVM 与图形转译层做成可插拔后端（接口见 LaunchBridge）。" +
                    "接入 Amethyst-Android / PojavLauncher 的原生库后，启动按钮会直接把命令交给后端执行。",
                fontSize = 10.sp,
                color = EchoTextDim.copy(alpha = 0.85f),
                lineHeight = 15.sp,
            )
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SettingHeader(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(EchoPrimary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = EchoPrimary, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = EchoText)
            Text(subtitle, fontSize = 10.sp, color = EchoTextDim)
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, color = EchoText)
            Text(subtitle, fontSize = 10.sp, color = EchoTextDim, lineHeight = 14.sp)
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF04231A),
                checkedTrackColor = EchoPrimary,
                uncheckedThumbColor = EchoTextDim,
                uncheckedTrackColor = EchoSurface,
                uncheckedBorderColor = Color(0xFF2A3446),
            ),
        )
    }
}

private fun hasAllFilesAccess(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()
