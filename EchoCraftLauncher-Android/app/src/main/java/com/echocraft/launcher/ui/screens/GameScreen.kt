package com.echocraft.launcher.ui.screens

import androidx.compose.foundation.background
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.echocraft.launcher.domain.model.Account
import com.echocraft.launcher.domain.model.LocalVersion
import com.echocraft.launcher.domain.model.ModLoader
import com.echocraft.launcher.ui.LauncherViewModel
import com.echocraft.launcher.ui.components.BlockAvatar
import com.echocraft.launcher.ui.components.EchoCard
import com.echocraft.launcher.ui.components.EchoPill
import com.echocraft.launcher.ui.components.EchoTag
import com.echocraft.launcher.ui.components.EmptyState
import com.echocraft.launcher.ui.components.SkinViewer
import com.echocraft.launcher.ui.sheets.SkinSheet
import com.echocraft.launcher.ui.theme.EchoDanger
import com.echocraft.launcher.ui.theme.EchoPrimary
import com.echocraft.launcher.ui.theme.EchoSecondary
import com.echocraft.launcher.ui.theme.EchoSurface
import com.echocraft.launcher.ui.theme.EchoSurfaceHigh
import com.echocraft.launcher.ui.theme.EchoText
import com.echocraft.launcher.ui.theme.EchoTextDim
import com.echocraft.launcher.ui.theme.EchoWarn

private enum class VersionFilter(val label: String, val type: String?) {
    ALL("全部", null),
    RELEASE("正式版", "release"),
    SNAPSHOT("快照", "snapshot"),
    OLD("远古版", "old"),
}

/**
 * 首页：本地版本列表 + 账户 + 启动入口。对应 FCL 的“游戏”页。
 */
@Composable
fun GameScreen(
    vm: LauncherViewModel,
    onOpenAccounts: () -> Unit,
    onGoDownload: () -> Unit,
    onGoSettings: () -> Unit,
) {
    val versions by vm.versions.collectAsStateWithLifecycle()
    val accountStore by vm.accounts.collectAsStateWithLifecycle()
    val selectedId by vm.selectedVersionId.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    var query by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf(VersionFilter.ALL) }
    var loaderFilter by remember { mutableStateOf<ModLoader?>(null) }
    var loaderMenu by remember { mutableStateOf(false) }
    var showSkin by remember { mutableStateOf(false) }

    val skinState by vm.skin.collectAsStateWithLifecycle()
    val skinImage by vm.skinBitmap.collectAsStateWithLifecycle()
    val pickSkin = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { vm.importSkin(it) }
    }

    val filtered = versions.filter { version ->
        val matchType = when (typeFilter) {
            VersionFilter.ALL -> true
            VersionFilter.OLD -> version.type.startsWith("old")
            else -> version.type == typeFilter.type
        }
        val matchLoader = loaderFilter == null || version.loader == loaderFilter
        val matchQuery = query.isBlank() ||
            version.id.contains(query, ignoreCase = true) ||
            version.loader.label.contains(query, ignoreCase = true)
        matchType && matchLoader && matchQuery
    }
    val selected = versions.firstOrNull { it.id == selectedId }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        // 顶部标题
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "游戏",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = EchoText,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    "${versions.size} 个版本 · ${accountStore.accounts.size} 个账户 · ${vm.backendName()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = EchoTextDim,
                )
            }
            IconButton(onClick = { vm.refreshVersions(); vm.refreshRuntimes() }) {
                Icon(Icons.Filled.Refresh, contentDescription = "刷新", tint = EchoTextDim)
            }
            Box {
                IconButton(onClick = { loaderMenu = true }) {
                    Icon(Icons.Filled.Tune, contentDescription = "筛选加载器", tint = EchoTextDim)
                }
                DropdownMenu(expanded = loaderMenu, onDismissRequest = { loaderMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("全部加载器") },
                        onClick = { loaderFilter = null; loaderMenu = false },
                    )
                    ModLoader.entries.forEach { loader ->
                        DropdownMenuItem(
                            text = { Text(loader.label) },
                            onClick = { loaderFilter = loader; loaderMenu = false },
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // 皮肤卡片：3D 预览 + 导入入口
        EchoCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SkinViewer(
                    bitmap = skinImage,
                    slim = skinState.slim,
                    modifier = Modifier.size(92.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("我的皮肤", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = EchoText)
                        Spacer(Modifier.width(6.dp))
                        EchoTag(text = if (skinState.slim) "纤细" else "经典", color = EchoSecondary)
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        skinState.label,
                        fontSize = 10.sp,
                        color = EchoTextDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        EchoPill(text = "导入皮肤", selected = true, onClick = { pickSkin.launch("image/*") })
                        EchoPill(text = "正版皮肤", selected = false, onClick = vm::useAccountSkin)
                        EchoPill(text = "放大", selected = false, onClick = { showSkin = true })
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // 搜索 + 类型筛选
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("搜索版本或加载器", style = MaterialTheme.typography.bodySmall) },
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

        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(VersionFilter.entries.toList()) { filter ->
                EchoPill(
                    text = filter.label,
                    selected = filter == typeFilter,
                    onClick = { typeFilter = filter },
                )
            }
            if (loaderFilter != null) {
                item {
                    EchoPill(
                        text = "${loaderFilter?.label} ✕",
                        selected = true,
                        onClick = { loaderFilter = null },
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // 版本列表
        if (filtered.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (versions.isEmpty()) {
                    EmptyState(
                        icon = Icons.Filled.Download,
                        title = "还没有安装任何版本",
                        description = "前往下载页安装一个我的世界 Java 版版本，或者把已有的版本目录放进游戏文件夹。",
                        actionLabel = "去下载",
                        onAction = onGoDownload,
                    )
                } else {
                    EmptyState(
                        icon = Icons.Filled.Tune,
                        title = "没有匹配的版本",
                        description = "换个关键词或清空筛选条件试试。",
                        actionLabel = "清空筛选",
                        onAction = {
                            query = ""
                            typeFilter = VersionFilter.ALL
                            loaderFilter = null
                        },
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
            ) {
                items(filtered, key = { it.id }) { version ->
                    VersionCard(
                        version = version,
                        selected = version.id == selectedId,
                        onSelect = { vm.selectVersion(version.id) },
                        onLaunch = {
                            vm.selectVersion(version.id)
                            vm.launch(version.id)
                        },
                        onInstall = {
                            vm.selectVersion(version.id)
                            vm.install(version.id)
                        },
                    )
                }
            }
        }

        // 底部启动栏
        LaunchBar(
            account = accountStore.selected,
            selectedVersion = selected,
            javaLabel = settings.javaPath.ifBlank {
                vm.runtimes.value.firstOrNull()?.displayName ?: "自动选择"
            },
            onOpenAccounts = onOpenAccounts,
            onGoSettings = onGoSettings,
            onLaunch = { selected?.let { vm.launch(it.id) } },
            onInstall = { selected?.let { vm.install(it.id) } },
        )
    }

    if (showSkin) {
        SkinSheet(
            vm = vm,
            onPickFile = { pickSkin.launch("image/*") },
            onDismiss = { showSkin = false },
        )
    }
}

@Composable
private fun VersionCard(
    version: LocalVersion,
    selected: Boolean,
    onSelect: () -> Unit,
    onLaunch: () -> Unit,
    onInstall: () -> Unit,
) {
    EchoCard(highlighted = selected, onClick = onSelect) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BlockAvatar(loader = version.loader)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        version.id,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = EchoText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(6.dp))
                    EchoTag(
                        text = version.typeLabel,
                        color = when {
                            version.type == "release" -> EchoPrimary
                            version.type == "snapshot" -> EchoWarn
                            else -> EchoDanger
                        },
                    )
                }
                Spacer(Modifier.height(5.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EchoTag(text = version.loader.label, color = EchoSecondary)
                    EchoTag(text = version.javaLabel, color = EchoTextDim)
                    if (!version.installed) EchoTag(text = "缺少核心", color = EchoDanger)
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    version.releaseTime.prettyDate(),
                    fontSize = 11.sp,
                    color = EchoTextDim.copy(alpha = 0.8f),
                )
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = CircleShape,
                color = if (version.installed) EchoPrimary.copy(alpha = 0.16f) else EchoSurfaceHigh,
                modifier = Modifier.size(40.dp),
                onClick = if (version.installed) onLaunch else onInstall,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (version.installed) Icons.Filled.PlayArrow else Icons.Filled.Download,
                        contentDescription = if (version.installed) "启动" else "下载",
                        tint = if (version.installed) EchoPrimary else EchoTextDim,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun LaunchBar(
    account: Account?,
    selectedVersion: LocalVersion?,
    javaLabel: String,
    onOpenAccounts: () -> Unit,
    onGoSettings: () -> Unit,
    onLaunch: () -> Unit,
    onInstall: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = EchoSurface,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = EchoSurfaceHigh,
                onClick = onOpenAccounts,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(30.dp).clip(CircleShape).background(EchoPrimary.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (account == null) {
                            Icon(Icons.Filled.Person, null, tint = EchoPrimary, modifier = Modifier.size(16.dp))
                        } else {
                            Text(
                                account.username.take(1).uppercase(),
                                color = EchoPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            account?.username ?: "添加账户",
                            fontSize = 13.sp,
                            color = EchoText,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            account?.displayType ?: "点击登录",
                            fontSize = 10.sp,
                            color = EchoTextDim,
                        )
                    }
                }
            }

            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    selectedVersion?.id ?: "未选择版本",
                    fontSize = 13.sp,
                    color = EchoText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "Java: $javaLabel",
                    fontSize = 10.sp,
                    color = EchoTextDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            IconButton(onClick = onGoSettings, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Filled.MoreVert, contentDescription = "更多设置", tint = EchoTextDim)
            }

            val installed = selectedVersion?.installed == true
            Button(
                onClick = if (installed) onLaunch else onInstall,
                enabled = selectedVersion != null && (account != null || !installed),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (installed) EchoPrimary else EchoSurfaceHigh,
                    contentColor = if (installed) Color(0xFF04231A) else EchoText,
                    disabledContainerColor = EchoSurfaceHigh,
                    disabledContentColor = EchoTextDim,
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Icon(
                    imageVector = if (installed) Icons.Filled.PlayArrow else Icons.Filled.Download,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    if (installed) "启动" else "安装",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                )
            }
        }
    }
}

internal fun String.prettyDate(): String {
    if (length < 10) return if (isBlank()) "未知时间" else this
    return substring(0, 10)
}
