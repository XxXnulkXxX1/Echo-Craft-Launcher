# 📱 Echo Craft Launcher · 手机版

想在手机上开一把 Minecraft: Java Edition？装这个。

安卓版 **EchoCraft Launcher**（`com.echocraft.launcher`），和 Windows 版同一套产品思路：
竖屏界面、微软正版登录、Modrinth 整合包、可拖拽旋转的 3D 皮肤预览。

- 当前版本：**1.2.0**
- 适装系统：Android 8.0（API 26）及以上
- 开发者：XxXnulkXxX
- 内核：Kotlin + Jetpack Compose，参考 [FoldCraftLauncher](https://github.com/FCL-Team/FoldCraftLauncher) 的产品形态独立实现

## 扫码下载

<img src="docs/mobile-qr.png" width="200" alt="扫码下载安卓安装包" />

手机相机或微信扫一下，直接下安装包。

## 直接下载

- 安装包（jsDelivr，国内较快）：https://cdn.jsdelivr.net/gh/XxXnulkXxX1/Echo-Craft-Launcher@main/dist/EchoCraftLauncher-Android-1.2.0.apk
- 备用直链（GitHub raw）：https://github.com/XxXnulkXxX1/Echo-Craft-Launcher/raw/main/dist/EchoCraftLauncher-Android-1.2.0.apk
- 源码目录：https://github.com/XxXnulkXxX1/Echo-Craft-Launcher/tree/main/EchoCraftLauncher-Android

## 安装步骤

1. 下载 `EchoCraftLauncher-Android-1.2.0.apk`；
2. 点开安装，系统提示「未知来源」时允许浏览器/文件管理器安装未知应用；
3. 首次启动会申请存储权限，用来读写 `versions/`、`mods/`、`modpacks/` 等目录，拒绝就装不了版本；
4. 装好后先在「设置」里确认下载源（国内用 BMCLAPI 镜像更快），再去「下载」页装游戏版本。

安装包已用 `CN=XxXnulkXxX` 的 release 密钥签名；小米/华为等机型若拦截，选「仍要安装」。

## 手机版有什么

- 竖屏布局，侧边栏切换启动 / 下载 / 联机 / 外观 / 设置
- 版本安装：官方清单 + BMCLAPI 镜像，逐文件 SHA-1 校验，继承链合并、natives 解压
- 微软正版登录：设备码流程，登录后自动套用官方皮肤
- 皮肤：导入 64×64 展开图、正版皮肤、内置默认皮肤，3D 小人可拖拽旋转
- 整合包：Modrinth 搜索 + `.mrpack` 一键装成独立实例
- 离线账户、Java 运行时匹配、启动命令构建

## 说明（重要）

游戏真正跑起来还需要 JVM + OpenGL 转译的安卓原生层（VirGL/Zink、LWJGL 移植）。
EchoCraft 把这层做成可插拔的 `LaunchBridge`：没接后端时，装版本、登录、下整合包、
生成并复制完整启动命令都能用，但点「启动游戏」不会进世界。接入方式见
[Android 端 README](EchoCraftLauncher-Android/README.md) 第四节。

本项目为 GPL-3.0，非官方项目，请支持正版 Minecraft。

