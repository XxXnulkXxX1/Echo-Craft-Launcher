package com.echocraft.launcher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echocraft.launcher.domain.model.ModLoader
import com.echocraft.launcher.ui.theme.EchoPrimary
import com.echocraft.launcher.ui.theme.EchoPurple
import com.echocraft.launcher.ui.theme.EchoSecondary
import com.echocraft.launcher.ui.theme.EchoSurface
import com.echocraft.launcher.ui.theme.EchoSurfaceHigh
import com.echocraft.launcher.ui.theme.EchoText
import com.echocraft.launcher.ui.theme.EchoTextDim
import com.echocraft.launcher.ui.theme.EchoWarn

/** 统一的卡片容器：圆角 + 细描边 + 可选点击涟漪。 */
@Composable
fun EchoCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    highlighted: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val base = modifier.fillMaxWidth()
    val shaped = base.clip(RoundedCornerShape(18.dp))
    Surface(
        modifier = if (onClick != null) shaped.clickable(onClick = onClick) else shaped,
        shape = RoundedCornerShape(18.dp),
        color = if (highlighted) Color(0xFF1B2A2A) else EchoSurface,
        border = BorderStroke(
            1.dp,
            if (highlighted) EchoPrimary.copy(alpha = 0.55f) else Color(0xFF232C3B),
        ),
    ) {
        Column(Modifier.padding(14.dp), content = content)
    }
}

@Composable
fun SectionTitle(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = EchoText)
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = EchoTextDim)
            }
        }
        trailing?.invoke()
    }
}

/** 小标签，用于版本类型、加载器、Java 版本等。 */
@Composable
fun EchoTag(
    text: String,
    color: Color = EchoPrimary,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text,
            fontSize = 10.sp,
            color = color,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

/** 可切换的筛选胶囊。 */
@Composable
fun EchoPill(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = if (selected) EchoPrimary.copy(alpha = 0.16f) else EchoSurfaceHigh,
        border = BorderStroke(1.dp, if (selected) EchoPrimary.copy(alpha = 0.6f) else Color.Transparent),
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            style = MaterialTheme.typography.bodySmall,
            color = if (selected) EchoPrimary else EchoTextDim,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
        )
    }
}

/** 版本左侧的方块图标，按加载器换配色，避免所有版本长得一样。 */
@Composable
fun BlockAvatar(loader: ModLoader, size: Dp = 44.dp, modifier: Modifier = Modifier) {
    val colors = when (loader) {
        ModLoader.FORGE -> listOf(Color(0xFF5A6B8C), Color(0xFF2E3A52))
        ModLoader.NEOFORGE -> listOf(Color(0xFFE0A15C), Color(0xFF6B4423))
        ModLoader.FABRIC -> listOf(Color(0xFF7FC6E8), Color(0xFF2A4E63))
        ModLoader.QUILT -> listOf(EchoPurple, Color(0xFF3B2C63))
        ModLoader.OPTIFINE -> listOf(Color(0xFF8FE06A), Color(0xFF2B4A1F))
        ModLoader.LITELOADER -> listOf(Color(0xFFD6C37A), Color(0xFF4A4326))
        ModLoader.VANILLA -> listOf(EchoPrimary, Color(0xFF14503F))
        ModLoader.UNKNOWN -> listOf(EchoSecondary, Color(0xFF23395B))
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size / 3.2f))
            .background(Brush.linearGradient(colors)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = loader.label.take(2).uppercase(),
            color = Color.White.copy(alpha = 0.92f),
            fontSize = (size.value / 4.4f).sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(EchoSurfaceHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = EchoTextDim, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = EchoText)
        Spacer(Modifier.height(6.dp))
        Text(
            description,
            style = MaterialTheme.typography.bodySmall,
            color = EchoTextDim,
            modifier = Modifier.padding(horizontal = 32.dp),
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onAction,
                colors = ButtonDefaults.buttonColors(containerColor = EchoPrimary, contentColor = Color(0xFF04231A)),
                shape = RoundedCornerShape(12.dp),
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(actionLabel, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun StatRow(label: String, value: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = EchoTextDim)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = EchoText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun LoadingDots(text: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(EchoWarn),
        )
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = EchoWarn)
    }
}
