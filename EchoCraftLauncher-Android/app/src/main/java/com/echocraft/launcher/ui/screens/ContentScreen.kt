package com.echocraft.launcher.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.echocraft.launcher.core.readableSize
import com.echocraft.launcher.domain.ContentScanner
import com.echocraft.launcher.domain.model.ContentEntry
import com.echocraft.launcher.ui.LauncherViewModel
import com.echocraft.launcher.ui.components.EchoCard
import com.echocraft.launcher.ui.components.EchoPill
import com.echocraft.launcher.ui.components.EchoTag
import com.echocraft.launcher.ui.components.EmptyState
import com.echocraft.launcher.ui.theme.EchoPrimary
import com.echocraft.launcher.ui.theme.EchoSecondary
import com.echocraft.launcher.ui.theme.EchoSurface
import com.echocraft.launcher.ui.theme.EchoSurfaceHigh
import com.echocraft.launcher.ui.theme.EchoText
import com.echocraft.launcher.ui.theme.EchoTextDim
import com.echocraft.launcher.ui.theme.EchoWarn

/**
 * 内容页：模组 / 资源包 / 光影 / 世界。对应 FCL 顶部那排内容标签。
 * 这些目录由游戏本体读取，启动器只负责展示与清理，不做打包解包。
 */
@Composable
fun ContentScreen(vm: LauncherViewModel) {
    val versions by vm.versions.collectAsStateWithLifecycle()
    val selectedId by vm.selectedVersionId.collectAsStateWithLifecycle()
    val refresh by vm.contentRefresh.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    var category by remember { mutableStateOf(ContentScanner.Category.MODS) }
    var targetVersion by remember { mutableStateOf<String?>(null) }

    val effectiveVersion = targetVersion ?: selectedId

    val entries by produceState(
        initialValue = emptyList<ContentEntry>(),
        effectiveVersion,
        category,
        refresh to settings.isolatedGameDir,
    ) {
        value = vm.contentEntries(category, effectiveVersion)
    }

    val folderPath = vm.contentDir(category, effectiveVersion)

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text("内容", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = EchoText)
        Spacer(Modifier.height(3.dp))
        Text(
            "当前实例：${effectiveVersion ?: "游戏根目录"} · ${if (settings.isolatedGameDir) "版本隔离已开启" else "未隔离"}",
            style = MaterialTheme.typography.bodySmall,
            color = EchoTextDim,
        )

        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ContentScanner.Category.entries.toList()) { item ->
                EchoPill(
                    text = item.label,
                    selected = item == category,
                    onClick = { category = item },
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        if (versions.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    EchoPill(
                        text = "根目录",
                        selected = targetVersion == null,
                        onClick = { targetVersion = null },
                    )
                }
                items(versions, key = { it.id }) { version ->
                    EchoPill(
                        text = version.id,
                        selected = targetVersion == version.id,
                        onClick = { targetVersion = version.id },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = EchoSurface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Folder, null, tint = EchoTextDim, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    folderPath,
                    fontSize = 10.sp,
                    color = EchoTextDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        if (entries.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                EmptyState(
                    icon = categoryIcon(category),
                    title = "这里还没有${category.label}",
                    description = emptyHint(category),
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(entries, key = { it.file.absolutePath }) { entry ->
                    ContentCard(
                        entry = entry,
                        categoryLabel = category.label,
                        onDelete = { vm.deleteContent(entry) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ContentCard(entry: ContentEntry, categoryLabel: String, onDelete: () -> Unit) {
    EchoCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (entry.isDirectory) EchoWarn.copy(alpha = 0.16f)
                        else EchoPrimary.copy(alpha = 0.14f),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (entry.isDirectory) Icons.Filled.Public else Icons.Filled.Extension,
                    contentDescription = null,
                    tint = if (entry.isDirectory) EchoWarn else EchoPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    entry.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = EchoText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EchoTag(text = categoryLabel, color = EchoSecondary)
                    EchoTag(text = entry.sizeBytes.readableSize(), color = EchoTextDim)
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "删除", tint = EchoTextDim, modifier = Modifier.size(18.dp))
            }
        }
    }
}

private fun categoryIcon(category: ContentScanner.Category) = when (category) {
    ContentScanner.Category.MODS -> Icons.Filled.Extension
    ContentScanner.Category.RESOURCE_PACKS -> Icons.Filled.Folder
    ContentScanner.Category.SHADERS -> Icons.Filled.Folder
    ContentScanner.Category.WORLDS -> Icons.Filled.Public
}

private fun emptyHint(category: ContentScanner.Category): String = when (category) {
    ContentScanner.Category.MODS -> "把 .jar 模组放进 mods 目录即可，支持 Forge / Fabric / NeoForge。"
    ContentScanner.Category.RESOURCE_PACKS -> "资源包（.zip）放入 resourcepacks，进游戏后在选项里启用。"
    ContentScanner.Category.SHADERS -> "光影包放入 shaderpacks，需要 Iris / OptiFine 等支持光影的加载器。"
    ContentScanner.Category.WORLDS -> "新建或导入的世界存档会出现在 saves 目录。"
}
