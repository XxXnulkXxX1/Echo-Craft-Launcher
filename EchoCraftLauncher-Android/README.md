# EchoCraft Launcher

**作者：XxXnulkXxX** ｜ 项目主页：<https://github.com/XxXnulkXxX1/Echo-Craft-Launcher>

安卓平台上的 **Minecraft: Java Edition 启动器**，参考 [FoldCraftLauncher (FCL)](https://github.com/FCL-Team/FoldCraftLauncher) 的产品形态与工程结构重新实现：

- 界面用 **Kotlin + Jetpack Compose** 全量重写（FCL 使用原生 View），深空底 + 薄荷绿主色；
- 逻辑层自研：版本继承链合并、依赖库 rules 判定、natives 解压、SHA-1 校验下载、启动参数构建；
- **微软正版登录**走设备码（device code）流程，和支持正版验证的服务器、皮肤系统对接；
- **Modrinth 整合包**搜索、下载、一键装成独立实例；
- 运行后端做成**可插拔**的，接入 Amethyst-Android / PojavLauncher 的原生库即可真正启动游戏。

> 启动器不包含游戏本体资源，也不包含 JVM/LWJGL 安卓移植层。首次安装需联网下载。

---

## 一、和 FCL 的对应关系

| 能力 | FCL | EchoCraft |
| --- | --- | --- |
| 版本目录约定 | `versions/<id>/<id>.json` | 完全一致 |
| 版本继承 | `inheritsFrom` 链式合并 | `VersionResolver` 父→子合并、库去重 |
| 下载源 | 官方 + BMCLAPI 镜像 | `DownloadSource` 枚举，默认 BMCLAPI，逐文件 SHA-1 校验 |
| 加载器 | Forge / NeoForge / Fabric / Quilt / OptiFine / LiteLoader | 从版本名与依赖库名识别，列表可筛选 |
| 版本隔离 | 默认开启 | `isolatedGameDir`，切换后 gameDir 指向 `versions/<id>` |
| Java 运行时 | 内置 8/17/21/25，可导入 | `JavaManager` 扫描 `runtime/*`，按版本 major 自动匹配 |
| 账户 | 离线 + 微软 | 离线完整可用；微软走 OAuth 设备码（XBL → XSTS → Minecraft Services） |
| 整合包 | CurseForge / Modrinth | Modrinth 搜索 + `.mrpack` 解析安装，独立实例 |
| 内容管理 | 模组/资源包/世界/光影 | 同样的四个分类 + 目录路径展示 |
| 触控 | 虚拟鼠标 + 按键映射 | 由运行后端负责（见下文） |
| 界面 | 侧边栏 + 卡片列表 | 侧边栏 + 卡片列表（Compose 重绘） |

## 二、目录结构

```
EchoCraftLauncher/
├─ app/src/main/java/com/echocraft/launcher/
│  ├─ EchoCraftApp.kt / AppContainer.kt      # Application + 手写依赖容器
│  ├─ MainActivity.kt                        # 唯一 Activity（edge-to-edge）
│  ├─ core/                                  # JSON、文件、哈希、日志
│  ├─ net/                                   # OkHttp、镜像改写、校验下载器
│  ├─ domain/
│  │  ├─ model/                              # 版本清单 / 账户 / 设置 / 内容
│  │  ├─ auth/MicrosoftAuth.kt               # 设备码 + XBL/XSTS + Minecraft 登录
│  │  ├─ modpack/ModrinthClient.kt           # Modrinth 搜索 / 版本 / 文件
│  │  ├─ modpack/ModpackInstaller.kt         # .mrpack 解析与实例化
│  │  ├─ VersionScanner.kt                   # 本地版本扫描
│  │  ├─ VersionResolver.kt                  # inheritsFrom 合并
│  │  ├─ VersionInstaller.kt                 # 安装（清单/核心库/资源/解压 natives）
│  │  ├─ LibraryRules.kt                     # rules、classifier、maven 路径
│  │  ├─ LaunchCommandBuilder.kt             # 启动命令 + 占位符替换
│  │  ├─ JavaManager.kt                      # JRE 发现与匹配
│  │  ├─ ContentScanner.kt                   # mods/resourcepacks/shaderpacks/saves
│  │  └─ GameLauncher.kt                     # 编排 + 后端探测
│  └─ ui/                                    # Compose 页面、弹层与组件
└─ app/src/main/res/                         # 主题、图标、清单
```

## 三、构建

```bash
# 环境：JDK 17+（推荐 21）、Android SDK Platform 35、Build-Tools 35.0.0
echo sdk.dir=/path/to/android-sdk > local.properties

./gradlew assembleDebug        # 产物：app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease      # 已签名 release（见第六节）
```

也可以直接用 Android Studio 打开根目录同步构建（AGP 8.7.3 / Kotlin 2.0.21 / Compose BOM 2024.10）。

国内网络如果拉依赖很慢：`settings.gradle.kts` 已经把阿里云镜像放在仓库列表最前面；
Gradle 本体下载慢时，可把 `gradle/wrapper/gradle-wrapper.properties` 里的
`distributionUrl` 换成 `https\://mirrors.huaweicloud.com/gradle/gradle-8.9-bin.zip`。

仓库 `dist/EchoCraftLauncher-Android-1.2.0.apk`（minSdk 26 / targetSdk 35）是已签名编译好的包，
可直接侧载安装；手机上下载与安装说明见仓库根的 [MOBILE.md](../MOBILE.md)。

## 四、启动后端说明（重要）

在 Android 上运行 Java 版，必须有 JVM + OpenGL 转译的**原生层**（`libjvm.so`、LWJGL 安卓移植、VirGL/Zink 渲染）。这部分不属于普通 Kotlin 代码，因此 EchoCraft 把它定义为插件式契约：

```kotlin
interface LaunchBridge {
    fun launch(command: List<String>)   // 交给后端执行
}
```

`BackendProbe` 会依次探测：

1. `com.echocraft.runtime.EchoLaunchBridge`
2. `net.kdt.pojavlaunch.EchoCraftBridge`

只要引入实现了该类的模块（例如把 Amethyst-Android 的 JRE 与图形层打包进来并写一个桥接类），启动按钮就会把完整命令交给后端，游戏真正跑起来。

**未接入后端时**，启动器依然可以：浏览/安装版本、登录账户、下载整合包、下载并校验全部文件、生成完整启动命令（可在启动面板复制），用于排错或二次开发。

## 五、微软账户登录

采用 OAuth 2.0 **设备码流程**，启动器不接触账号密码：

1. 在 [Azure 门户](https://portal.azure.com/#view/Microsoft_AAD_RegisteredApps/ApplicationsListBlade) 注册应用，平台选「移动和桌面应用」，开启**公共客户端流**；
2. 把「应用程序(客户端) ID」填到 **设置 → 微软账户 → Client ID**；
3. 打开账户面板 → 微软账户登录，面板会显示 `user_code` 与 `https://microsoft.com/link`，复制验证码在浏览器里完成授权；
4. 启动器轮询令牌，随后依次完成 Xbox Live 认证、XSTS 授权、Minecraft Services 登录，并拉取正版档案（UUID / 皮肤）；
5. 成功后账户写入本地，`refreshToken` 一并保存用于后续续期。

错误码已做中文映射：无 Xbox 账户（2148916233）、未成年账户受限（2148916238）、未购买 Java 版（profile 404）等。

## 六、皮肤

- 正版账户登录后自动读取官方皮肤（`profile.skins[].url`），并缓存到本地避免重复下载；
- 离线账户可以「导入皮肤」：选一张 **64×64** 的皮肤展开图（PNG）即可，导入时按 (54,20) 是否透明自动判断经典/纤细手臂；
- 内置一张默认皮肤，没导入也没登录时也能看到小人；
- 首页皮肤卡片和「放大」弹层里的 3D 小人可以拖拽旋转：渲染器用正交投影 + 画家算法，每个面都是平行四边形，直接以仿射矩阵 + BitmapShader 贴图，不依赖 OpenGL。

## 七、整合包（Modrinth）

下载页切到「整合包」分栏即可搜索、安装：

- 数据来自 Modrinth 开放 API（`/v2/search`、`/v2/project/{id}/version`），无需 token；
- `.mrpack` 本质是 zip：读 `modrinth.index.json`，按 `files[].downloads` 下载并校验 SHA-1，`overrides/` 原样铺到实例目录；
- 安装结果为 `versions/<slug>/` 的独立实例（含版本 json 与 client.jar），安装后自动切到该实例；
- **加载器不代装**：若本地没有对应的 Fabric/Forge/NeoForge 版本，会安装原版作为底座并在日志里说明，需要自行补装加载器。

## 七、签名发布

工程根的 `keystore.properties`（已被 `.gitignore` 忽略）提供签名参数：

```properties
storeFile=D:/Android/keystore/echocraft.jks
storePassword=******
keyAlias=echocraft
keyPassword=******
```

自行生成密钥：

```bash
keytool -genkeypair -v -keystore echocraft.jks -alias echocraft \
  -keyalg RSA -keysize 2048 -validity 10000
```

`assembleRelease` 会自动带上该签名；文件缺失时退回未签名产物，不会阻断构建。

## 八、已实现的功能清单

- [x] 本地版本扫描、类型/加载器筛选、搜索
- [x] 官方清单 + BMCLAPI 镜像下载，逐文件 SHA-1 校验、`.part` 原子落盘
- [x] 版本安装：清单 → 继承链补全 → client.jar → libraries（rules 过滤）→ natives 解压 → 资源索引 → 资源文件
- [x] 并发下载（可配置 1~16），进度与日志实时展示，可取消
- [x] 离线账户（MD5 离线 UUID）、账户切换/移除，本地持久化
- [x] 微软正版账户：设备码登录、XBL/XSTS/Minecraft 认证链、令牌持久化
- [x] Modrinth 整合包搜索与 `.mrpack` 安装（独立实例、SHA-1 校验、overrides 落盘）
- [x] Java 运行时扫描与按版本自动匹配
- [x] 启动命令构建：classpath、`-Djava.library.path`、内存、占位符、条件参数（`rules` + `value`）
- [x] 内存/渲染器/全屏/版本隔离/下载源/并发数设置
- [x] 内容管理：模组、资源包、光影、世界（查看路径、删除）
- [x] 深色 Compose 主题、自适应图标（沿用桌面版 EchoCraft Launcher 的 ECL 标识）、侧边栏导航、底部启动栏
- [x] 竖屏布局（手机上一律竖持，避免横屏挤压列表）
- [x] 皮肤系统：正版账户自动带官方皮肤、可导入 64×64 展开图、内置默认皮肤，首页与预览弹层均有可拖拽旋转的 3D 小人

## 九、后续路线

1. 加载器安装器（Fabric / Forge / NeoForge 的 installer 解析）
2. 整合包更新检测与 CurseForge 源
3. Java 运行时在线下载与校验
4. 接入 Amethyst 后端：虚拟鼠标、按键映射、渲染器切换

## 十、致谢与许可

- 产品形态与架构参考：[FoldCraftLauncher](https://github.com/FCL-Team/FoldCraftLauncher)（GPL-3.0）
- 版本安装与继承处理参考：HMCL
- JVM / OpenGL 转译后端：Amethyst-Android、PojavLauncher
- 整合包数据：Modrinth 开放 API

本项目以 **GPL-3.0** 发布，详见 `LICENSE`。二次分发需保留相同许可。
