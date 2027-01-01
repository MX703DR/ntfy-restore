# ntfy 订阅恢复

An LSPosed module that restores missing start actions for the ntfy Android subscription service.

[下载公开版 APK](https://github.com/MX703DR/ntfy-restore/releases/latest)

当 Android 重新创建 ntfy 的订阅服务时，前台服务可能已经运行，消息订阅却没有恢复。这个模块只在两种启动请求缺少动作时补上 `START`，让 ntfy 自己重新处理订阅。

## 工作方式

| 启动请求 | 处理 |
| --- | --- |
| 系统重建服务，传入空 Intent | 构造指向原订阅服务的 `START` 请求 |
| 移除最近任务后，服务收到缺少 action 的显式请求 | 检查组件、包名和附加属性，复制匹配的请求并补上 `START` |
| 显式 `START`、`STOP` 或任意其他已有动作 | 原样传递 |
| 同一进程在显式 `STOP` 之后收到延迟的恢复请求 | 保留原处理，直到再次收到显式 `START` |

**兼容性依据实际服务接口判断。** 模块不查询 ntfy 版本名或版本号。只在 ntfy 主进程加载，并要求 `io.heckel.ntfy.service.SubscriberService` 自己声明公开实例方法 `int onStartCommand(Intent, int, int)`。找不到服务或签名不符时跳过拦截。即使接口不变，宿主改变动作语义也可能影响效果。

模块需要系统允许 ntfy 重新启动。用户强行停止、厂商禁止后台重启、网络故障、通知权限和勿扰设置仍会影响实际送达。模块不会启动额外的守护进程、创建网络连接、申请唤醒锁或改变系统设置。

## 安装和验证

所有设备使用同一份公开 APK，包名为 `com.mx703.ntfyrestore`。安装包不包含任何设备、账户、订阅或服务器配置。模块没有独立的设置页面。

1. 在支持 libxposed API 102 的设备上安装 Releases 中的 APK。
2. 安装后在 LSPosed 中启用「ntfy 订阅恢复」。作用域只选 `io.heckel.ntfy`，无需勾选系统框架。
3. 单独重启 ntfy 并打开一次。在 ntfy 内配置自己的服务器、授权、主题和即时订阅。已配置的设备直接沿用原设置，无需重新输入。可在 LSPosed 日志中过滤 `NtfyRestore` 检查加载情况。
4. 将 ntfy 留在后台，移除它的最近任务。稍后从另一台设备往自己的测试主题发送一条带唯一标记的消息。先确认系统通知，再打开 ntfy 核对消息。也可以在系统自然回收并重建进程后重复验证。

更新时使用同包名、同签名的公开 APK 覆盖安装，核对作用域并重启 ntfy。若使用过包名不同的早期自行构建版本，请先停用旧模块，避免同时加载两份。要停用本模块，在 LSPosed 内取消启用，然后重新启动并打开 ntfy。无需清除 ntfy 数据。

## 构建

使用 JDK 21、Android SDK 37、Build Tools 37.0.0。工程自带 Gradle Wrapper。指定 Android SDK 路径后，在项目根目录运行以下命令。

```sh
./gradlew :app:test :app:assembleDebug
```

Windows PowerShell 可使用

```powershell
.\gradlew.bat :app:test :app:assembleDebug
```

调试包位于 `app/build/outputs/apk/debug/app-debug.apk`。运行 `:app:assembleRelease` 生成未签名的 release 包，签名材料由发布者在仓库外管理。自行签名的 APK 与公开版签名不同时无法相互覆盖。仅需使用模块时，直接安装 Releases 提供的 APK 即可。

## 自动构建和发布

[GitHub Actions](https://github.com/MX703DR/ntfy-restore/actions/workflows/android.yml) 在推送到 `main` 或向 `main` 提交拉取请求时运行单元测试、构建未签名 APK 并核验包名和模块作用域。这些任务不使用签名密钥。

发布新版时，维护者先在 [app/build.gradle](app/build.gradle) 中递增 `versionCode`，更新 `versionName` 并将改动提交到 `main`。确认构建通过后，在对应提交上创建并推送与版本名一致的 `v主版本.次版本.修订号` 标签。例如发布 1.2.0 时执行

```sh
git tag v1.2.0
git push origin refs/tags/v1.2.0
```

标签必须指向 `main` 已包含的提交。发布流程重新测试和构建，在独立的 `release-signing` 环境中签名并核对证书，最后通过单独的任务创建 GitHub Release，附带 APK 和 SHA-256 校验文件。下载 APK 后可查看同名的 `.sha256` 文件核对哈希。

本仓库的 `v*.*.*` 标签受规则集保护，仅管理员可以创建或更改。签名环境只接受这类标签，环境密钥为 `ANDROID_SIGNING_STORE_B64` 和 `ANDROID_SIGNING_PASSWORD`。签名任务只下载本次构建的 APK，无需检出源码或运行 Gradle。发布任务有写入 Release 的权限，无法通过该任务直接读取签名环境密钥。

## 源码与诊断

- [模块入口](app/src/main/java/com/mx703/ntfyrestore/ModuleEntry.java) 在 `onPackageReady` 中用目标类加载器定位服务，再安装单个拦截器。原方法只调用一次，保留 flags 和 startId。
- [恢复规则](app/src/main/java/com/mx703/ntfyrestore/RestorePolicy.java) 包含进程范围、方法签名、动作判定和进程内停止保护。无 action 的请求还需匹配目标组件与限定包名，并且没有 data、type、categories、selector 或 clipData。模块不解析 extras。形态完全相同的请求无法区分来源。
- [测试](app/src/test/java/com/mx703/ntfyrestore) 覆盖动作透传、停止保护、服务接口变化、方法重载和继承等情况。
- [框架配置](app/src/main/resources/META-INF/xposed) 使用静态作用域、保护模式并关闭热重载。[构建配置](app/build.gradle) 通过 `compileOnly 'io.github.libxposed:api:102.0.0'` 引用框架。

模块运行在 ntfy 进程内，APK 未声明权限或独立组件。日志只记录安装状态、匹配分支和异常类型，不包含服务器地址、订阅内容或认证信息。

| 日志 | 含义 |
| --- | --- |
| `event=installed` | 已安装订阅服务拦截器 |
| `reason=null_intent` | 已处理空 Intent |
| `reason=missing_action` | 已处理缺少 action 的显式请求 |
| `NR01` | 服务或方法签名不匹配 |
| `NR02` | 服务类加载或拦截安装失败 |
| `NR04` | 判断请求时发生异常，原样传递 |
