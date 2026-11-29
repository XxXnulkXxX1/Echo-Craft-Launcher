package com.echocraft.launcher.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.echocraft.launcher.domain.model.DownloadSourceSetting
import com.echocraft.launcher.domain.model.LocalVersion
import com.echocraft.launcher.domain.model.RemoteVersion
import com.echocraft.launcher.ui.LauncherViewModel
import com.echocraft.launcher.ui.components.EchoCard
import com.echocraft.launcher.ui.components.EchoPill
import com.echocraft.launcher.ui.components.EchoTag
import com.echocraft.launcher.ui.components.LoadingDots
import com.echocraft.launcher.ui.theme.EchoDanger
import com.echocraft.launcher.ui.theme.EchoPrimary
import com.echocraft.launcher.ui.theme.EchoSecondary
import com.echocraft.launcher.ui.theme.EchoSurface
import com.echocraft.launcher.ui.theme.EchoSurfaceHigh
import com.echocraft.launcher.ui.theme.EchoText
import com.echocraft.launcher.ui.theme.EchoTextDim
import com.echocraft.launcher.ui.theme.EchoWarn

private enum class RemoteFilter(val label: String) {
    ALL("全部"),
    RELEASE("正式版"),
    SNAPSHOT("快照"),
    OLD("远古版"),
}

/**
 * 下载页：从官方/镜像清单拉取全量版本并安装。对应 FCL 的“下载”页。
 */
@Composable
fun DownloadScreen(vm: LauncherViewModel, onInstalled: () -> Unit) {
    val remote by vm.remoteVersions.collectAsStateWithLifecycle()
    val loading by vm.remoteLoading.collectAsStateWithLifecycle()
    val error by vm.remoteError.collectAsStateWithLifecycle()
    val local by vm.versions.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val installState by vm.installState.collectAsStateWithLifecycle()

    var filter by remember { mutableStateOf(RemoteFilter.RELEASE) }
    var query by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf(0) }
    val modpackState by vm.modpacks.collectAsStateWithLifecycle()
    val installedIds = remember(local) { local.filter { it.installed }.map { v: LocalVersion -> v.id }.toSet() }

    LaunchedEffect(Unit) {
        if (remote.isEmpty()) vm.refreshRemoteVersions()
    }

    val filtered = remote.filter { version ->
        val typeOk = when (filter) {
            RemoteFilter.ALL -> true
            RemoteFilter.RELEASE -> version.type == "release"
            RemoteFilter.SNAPSHOT -> version.type == "snapshot"
            RemoteFilter.OLD -> version.type.startsWith("old")
        }
        typeOk && (query.isBlank() || version.id.contains(query, ignoreCase = true))
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("下载", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = EchoText)
                Spacer(Modifier.height(3.dp))
                Text(
                    when {
                        tab == 1 && modpackState.loading -> "正在请求 Modrinth…"
                        tab == 1 -> "整合包 · 来自 Modrinth 开放 API"
                        loading -> "正在获取版本清单…"
                        else -> "共 ${remote.size} 个官方版本可安装"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = EchoTextDim,
                )
            }
            IconButton(onClick = {
                if (tab == 1) vm.searchModpacks(modpackState.query) else vm.refreshRemoteVersions()
            }) {
                Icon(Icons.Filled.Refresh, contentDescription = "刷新", tint = EchoTextDim)
            }
        }

        Spacer(Modifier.height(10.dp))

        // 分栏：游戏版本 / 整合包
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EchoPill(text = "游戏版本", selected = tab == 0, onClick = { tab = 0 })
            EchoPill(text = "整合包", selected = tab == 1, onClick = { tab = 1 })
        }

        Spacer(Modifier.height(10.dp))

        if (tab == 1) {
            ModpackPane(vm)
            return@Column
        }

        // 下载源
        EchoCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CloudDownload, null, tint = EchoPrimary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("下载源", fontSize = 13.sp, color = EchoText, fontWeight = FontWeight.Medium)
                    Text(
                        when (settings.downloadSource) {
                            DownloadSourceSetting.BMCLAPI -> "BMCLAPI 镜像 · 国内推荐"
                            DownloadSourceSetting.OFFICIAL -> "Mojang 官方源 · 可能较慢"
                        },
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
                                downloadSource = when (settings.downloadSource) {
                                    DownloadSourceSetting.BMCLAPI -> DownloadSourceSetting.OFFICIAL
                                    DownloadSourceSetting.OFFICIAL -> DownloadSourceSetting.BMCLAPI
                                },
                            )
                        }
                        vm.refreshRemoteVersions()
                    },
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "安装时会校验每个文件的 SHA-1，镜像内容异常会被拒绝写入。",
                fontSize = 10.sp,
                color = EchoTextDim.copy(alpha = 0.8f),
            )
        }

        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("搜索版本号", style = MaterialTheme.typography.bodySmall) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            textStyle = MaterialTheme.typography.bodyMedium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = EchoSurface,
                unfocusedContainerColor = EchoSurface,
                focusedBorderColor = EchoPrimary.copy(alpha = 0.5f),
                unfocusedBorderColor = Color(0xFF232C3B),
                cursorColor = EchoPrimary,
            ),
        )

        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(RemoteFilter.entries.toList()) { item ->
                EchoPill(text = item.label, selected = item == filter, onClick = { filter = item })
            }
        }

        Spacer(Modifier.height(8.dp))

        if (error != null) {
            Surface(
                color = EchoDanger.copy(alpha = 0.12f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text("版本清单获取失败", color = EchoDanger, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text(error ?: "", color = EchoTextDim, fontSize = 11.sp)
                    Spacer(Modifier.height(8.dp))
                    EchoPill(text = "重试", selected = true, onClick = { vm.refreshRemoteVersions() })
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        if (loading && remote.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = EchoPrimary, strokeWidth = 2.dp)
                    Spacer(Modifier.height(10.dp))
                    LoadingDots("正在连接下载源")
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
            ) {
                items(filtered, key = { it.id }) { version ->
                    RemoteVersionCard(
                        version = version,
                        installed = installedIds.contains(version.id),
                        installing = installState?.versionId == version.id && installState?.running == true,
                        progress = if (installState?.versionId == version.id) installState?.fraction ?: 0f else 0f,
                        onInstall = {
                            vm.install(version.id)
                            onInstalled()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun RemoteVersionCard(
    version: RemoteVersion,
    installed: Boolean,
    installing: Boolean,
    progress: Float,
    onInstall: () -> Unit,
) {
    EchoCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        version.id,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = EchoText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(6.dp))
                    EchoTag(
                        text = when (version.type) {
                            "release" -> "正式版"
                            "snapshot" -> "快照"
                            else -> "远古版"
                        },
                        color = when (version.type) {
                            "release" -> EchoPrimary
                            "snapshot" -> EchoWarn
                            else -> EchoDanger
                        },
                    )
                    if (installed) {
                        Spacer(Modifier.width(4.dp))
                        EchoTag(text = "已安装", color = EchoSecondary)
                    }
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    (version.releaseTime ?: version.time ?: "").prettyDate(),
                    fontSize = 11.sp,
                    color = EchoTextDim,
                )
            }
            Spacer(Modifier.width(8.dp))
            if (installing) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EchoSurfaceHigh,
                    modifier = Modifier.width(78.dp),
                ) {
                    Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Text("${(progress * 100).toInt()}%", fontSize = 11.sp, color = EchoPrimary)
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(3.dp),
                            color = EchoPrimary,
                            trackColor = EchoSurface,
                        )
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (installed) EchoSurfaceHigh else EchoPrimary.copy(alpha = 0.16f),
                    onClick = onInstall,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.Download,
                            contentDescription = null,
                            tint = if (installed) EchoTextDim else EchoPrimary,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (installed) "重装" else "安装",
                            fontSize = 12.sp,
                            color = if (installed) EchoTextDim else EchoPrimary,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}
