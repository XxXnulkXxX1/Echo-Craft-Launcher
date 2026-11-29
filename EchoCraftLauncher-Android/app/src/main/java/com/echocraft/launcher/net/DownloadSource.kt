package com.echocraft.launcher.net

/**
 * 下载源。官方源在中国大陆经常超时，因此默认走 BMCLAPI 镜像（与 FCL / HMCL 的做法一致），
 * 并且每次下载都会做 SHA-1 校验，镜像出错时不会污染本地文件。
 */
enum class DownloadSource(val label: String, val manifestUrl: String) {
    BMCLAPI(
        label = "BMCLAPI 镜像（推荐）",
        manifestUrl = "https://bmclapi2.bangbang93.com/mc/game/version_manifest_v2.json",
    ),
    OFFICIAL(
        label = "Mojang 官方源",
        manifestUrl = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json",
    );

    /**
     * 把清单里出现的官方 URL 改写成本下载源可用的地址。
     * 官方源保持原样；镜像源替换域名，路径规则与 BMCLAPI 文档一致。
     */
    fun map(url: String): String {
        if (this == OFFICIAL || url.isBlank()) return url
        return when {
            url.startsWith("https://libraries.minecraft.net/") ->
                url.replace("https://libraries.minecraft.net/", "https://bmclapi2.bangbang93.com/maven/")

            url.startsWith("https://resources.download.minecraft.net/") ->
                url.replace(
                    "https://resources.download.minecraft.net/",
                    "https://bmclapi2.bangbang93.com/assets/",
                )

            url.startsWith("https://launchermeta.mojang.com/") ||
                url.startsWith("https://piston-meta.mojang.com/") ||
                url.startsWith("https://piston-data.mojang.com/") ->
                url.replace("https://launchermeta.mojang.com", "https://bmclapi2.bangbang93.com")
                    .replace("https://piston-meta.mojang.com", "https://bmclapi2.bangbang93.com")
                    .replace("https://piston-data.mojang.com", "https://bmclapi2.bangbang93.com")

            else -> url
        }
    }
}
