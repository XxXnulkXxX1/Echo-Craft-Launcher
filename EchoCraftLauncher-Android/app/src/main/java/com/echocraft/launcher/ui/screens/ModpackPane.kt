package com.echocraft.launcher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.echocraft.launcher.domain.modpack.ModrinthHit
import com.echocraft.launcher.ui.LauncherViewModel
import com.echocraft.launcher.ui.components.EchoCard
import com.echocraft.launcher.ui.components.EchoPill
import com.echocraft.launcher.ui.components.EchoTag
import com.echocraft.launcher.ui.theme.EchoDanger
import com.echocraft.launcher.ui.theme.EchoPrimary
import com.echocraft.launcher.ui.theme.EchoSecondary
import com.echocraft.launcher.ui.theme.EchoSurface
import com.echocraft.launcher.ui.theme.EchoText
import com.echocraft.launcher.ui.theme.EchoTextDim

/**
 * 整合包分栏：数据来自 Modrinth 开放 API，安装走 ModpackInstaller。
 * 与 FCL 一样，整合包会装成一个独立实例，避免污染原版目录。
 */
@Composable
fun ModpackPane(vm: LauncherViewModel) {
    val state by vm.modpacks.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        if (state.hits.isEmpty()) vm.searchModpacks("")
    }

    Column(Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("搜索整合包（如 空岛、RLCraft）", style = androidx.compose.material3.MaterialTheme.typography.bodySmall) },
            singleLine = true,
            leadingIcon = { Icon(Icons.Filled.Search, null, tint = EchoTextDim, modifier = Modifier.size(16.dp)) },
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { vm.searchModpacks(query) }),
            textStyle = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = EchoSurface,
                unfocusedContainerColor = EchoSurface,
                focusedBorderColor = EchoPrimary.copy(alpha = 0.5f),
                unfocusedBorderColor = Color(0xFF232C3B),
                cursorColor = EchoPrimary,
            ),
        )

        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (state.loading) "正在请求 Modrinth…" else "共 ${state.hits.size} 个整合包",
                fontSize = 10.sp,
                color = EchoTextDim,
                modifier = Modifier.weight(1f),
            )
            EchoPill(text = "搜索", selected = true, onClick = { vm.searchModpacks(query) })
        }

        if (state.error != null) {
            Spacer(Modifier.height(8.dp))
            Surface(
                color = EchoDanger.copy(alpha = 0.12f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    state.error ?: "",
                    modifier = Modifier.padding(12.dp),
                    fontSize = 11.sp,
                    color = EchoDanger,
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        if (state.loading && state.hits.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = EchoPrimary)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(state.hits, key = { it.projectId }) { hit ->
                ModpackRow(hit) { vm.installModpack(hit) }
            }
            item { Spacer(Modifier.height(80.dp)) }
        }
    }
}

@Composable
private fun ModpackRow(hit: ModrinthHit, onInstall: () -> Unit) {
    EchoCard {
        Row(verticalAlignment = Alignment.Top) {
            // 没有图片加载库，用首字母方块代替封面，避免引入额外依赖
            Box(
                Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(EchoPrimary.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    hit.title.take(1).uppercase(),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = EchoPrimary,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        hit.title,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = EchoText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(6.dp))
                    EchoTag(text = compactCount(hit.downloads), color = EchoSecondary)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    hit.description,
                    fontSize = 10.sp,
                    color = EchoTextDim,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 14.sp,
                )
                if (hit.categories.isNotEmpty()) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        hit.categories.take(4).joinToString(" · "),
                        fontSize = 9.sp,
                        color = EchoSecondary.copy(alpha = 0.7f),
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            EchoPill(text = "安装", selected = true, onClick = onInstall)
        }
    }
}

private fun compactCount(value: Long): String = when {
    value >= 1_000_000 -> String.format("%.1fM", value / 1_000_000.0)
    value >= 1_000 -> String.format("%.1fk", value / 1_000.0)
    else -> value.toString()
}
