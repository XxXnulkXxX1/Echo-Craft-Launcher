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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.echocraft.launcher.R
import com.echocraft.launcher.ui.components.EchoCard
import com.echocraft.launcher.ui.components.EchoTag
import com.echocraft.launcher.ui.components.SectionTitle
import com.echocraft.launcher.ui.components.StatRow
import com.echocraft.launcher.ui.theme.EchoPrimary
import com.echocraft.launcher.ui.theme.EchoSecondary
import com.echocraft.launcher.ui.theme.EchoText
import com.echocraft.launcher.ui.theme.EchoTextDim
import com.echocraft.launcher.ui.theme.EchoWarn

@Composable
fun AboutScreen() {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text("关于", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = EchoText)
        Spacer(Modifier.height(12.dp))

        EchoCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.linearGradient(listOf(EchoPrimary, EchoSecondary))),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("ECL", color = Color(0xFF04231A), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("EchoCraft Launcher", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = EchoText)
                    Text("安卓上的我的世界 Java 版启动器", fontSize = 11.sp, color = EchoTextDim)
                    Text("作者：${stringResource(R.string.app_author)}", fontSize = 11.sp, color = EchoSecondary)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        EchoTag(text = "v1.0.0", color = EchoPrimary)
                        EchoTag(text = "GPL-3.0", color = EchoSecondary)
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        EchoCard {
            SectionTitle("能力", "围绕“装得上、配得好、起得动”三件事")
            Spacer(Modifier.height(8.dp))
            StatRow("版本管理", "多版本 / 加载器 / 版本隔离")
            StatRow("安装下载", "官方清单 + BMCLAPI 镜像，SHA-1 校验")
            StatRow("整合包", "Modrinth 搜索与 .mrpack 一键安装为实例")
            StatRow("账户", "离线账户 + 微软正版设备码登录")
            StatRow("运行环境", "Java 8 / 17 / 21 自动匹配")
            StatRow("内容管理", "模组 / 资源包 / 光影 / 世界")
            StatRow("启动命令", "继承链合并、natives 解压、占位符替换")
        }

        Spacer(Modifier.height(10.dp))

        EchoCard {
            SectionTitle("关于本项目", "作者 XxXnulkXxX")
            Spacer(Modifier.height(8.dp))
            Text(
                "项目主页：https://github.com/XxXnulkXxX1/Echo-Craft-Launcher\n" +
                    "微软登录需要自备 Azure 应用 Client ID（设置 → 微软账户）。",
                fontSize = 11.sp,
                color = EchoTextDim,
                lineHeight = 17.sp,
            )
        }

        Spacer(Modifier.height(10.dp))

        EchoCard {
            SectionTitle("致谢与许可", "站在这些开源项目的肩膀上")
            Spacer(Modifier.height(8.dp))
            Text(
                "架构与产品形态参考 FoldCraftLauncher（FCL Team，GPL-3.0）：\n" +
                    "版本目录约定、镜像与校验策略、设置分组、内容管理分类。\n\n" +
                    "安装与启动流程参考 HMCL 的版本继承处理方式；\n" +
                    "JVM/OpenGL 转译后端由 Amethyst-Android 与 PojavLauncher 提供。\n\n" +
                    "本项目以 GPL-3.0 发布，二次分发请保留同样许可。",
                fontSize = 11.sp,
                color = EchoTextDim,
                lineHeight = 17.sp,
            )
        }

        Spacer(Modifier.height(10.dp))

        EchoCard {
            SectionTitle("说明")
            Spacer(Modifier.height(6.dp))
            Text(
                "启动器本身不包含游戏本体资源，首次安装需要联网下载。\n" +
                    "在手机上运行 Java 版依赖 JVM 后端，未接入后端时仅能完成安装、配置与命令构建。",
                fontSize = 11.sp,
                color = EchoWarn.copy(alpha = 0.9f),
                lineHeight = 17.sp,
            )
        }

        Spacer(Modifier.height(14.dp))
        Text(
            "© 2026 XxXnulkXxX",
            fontSize = 10.sp,
            color = EchoTextDim.copy(alpha = 0.6f),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(20.dp))
    }
}
