# 构建与发布

## 本地构建

安装 JDK 21、Android SDK Platform 37 和 Build Tools 37.0.0。用 `ANDROID_HOME` 或 `local.properties` 的 `sdk.dir` 指定 SDK 目录，在项目根目录运行 Gradle Wrapper。

Linux 和 macOS

```sh
./gradlew :app:test :app:assembleDebug
```

Windows PowerShell

```powershell
.\gradlew.bat :app:test :app:assembleDebug
```

调试包在 `app/build/outputs/apk/debug/app-debug.apk`。运行 `:app:assembleRelease` 可以生成未签名的发布包。自行签名的 APK 与公开版签名不同时，不能相互覆盖安装。

## 发布新版

[Android 工作流](.github/workflows/android.yml) 在推送到 `main` 或向 `main` 提交拉取请求时运行测试、构建未签名 APK，并检查包名和作用域。普通构建用不到签名密钥。

1. 在 [app/build.gradle](app/build.gradle) 里递增 `versionCode`，更新 `versionName`，把改动合入 `main`。
2. 等 [GitHub Actions](https://github.com/MX703DR/ntfy-restore/actions/workflows/android.yml) 通过，在要发布的提交上打标签。标签为小写 `v` 加完整版本名。发布 1.2.0 时，在对应提交上执行

   ```sh
   git tag v1.2.0
   git push origin refs/tags/v1.2.0
   ```

3. 在 [Releases](https://github.com/MX703DR/ntfy-restore/releases) 核对 APK 和同名的 `.sha256` 文件。

标签必须指向 `main` 已包含的提交。工作流会重新测试和构建，核对 APK 版本与标签，再把未签名的 APK 交给 `release-signing` 环境签名。签名任务检查证书指纹，通过后由独立的发布任务创建 Release。

仓库将 `v*.*.*` 标签的创建和修改权限限制给管理员。签名环境只允许这类标签，使用 `ANDROID_SIGNING_STORE_B64` 和 `ANDROID_SIGNING_PASSWORD` 两项环境密钥。签名任务无需检出源码或运行 Gradle，发布任务也无需访问签名密钥。

## 兼容性和日志

[模块入口](app/src/main/java/com/mx703/ntfyrestore/ModuleEntry.java) 只在 ntfy 主进程中加载。模块按服务接口匹配，不检查 ntfy 版本号。`io.heckel.ntfy.service.SubscriberService` 必须自行声明公开的实例方法 `int onStartCommand(Intent, int, int)`。即使方法签名没变，ntfy 改动对 `START` 的处理也可能影响结果。

[恢复规则](app/src/main/java/com/mx703/ntfyrestore/RestorePolicy.java) 对没有 action 的非空 Intent 做额外检查。组件必须是 ntfy 的订阅服务，包名必须限定为 `io.heckel.ntfy`，且不能带 data、type、categories、selector 或 clipData。模块不解析 extras，无法区分格式完全相同的请求来自哪里。替换 Intent 时保留原来的 flags 和 startId，原方法只调用一次。

在 LSPosed 日志或 logcat 里搜索 `NtfyRestore`。

| 日志 | 含义 |
| --- | --- |
| `event=installed` | 已挂接订阅服务的启动方法 |
| `event=restore reason=null_intent` | 收到空 Intent，已构造带 `START` 的请求 |
| `event=restore reason=missing_action` | 请求符合重启格式，已补上 `START` |
| `NR01` | 服务类型或方法签名不匹配 |
| `NR02` | 加载服务类或挂接方法失败 |
| `NR04` | 处理请求时出错，沿用原参数 |

`event=restore` 在调用原方法前记录。检查重连是否成功，仍需核对 ntfy 的连接状态和实际收件情况。

[单元测试](app/src/test/java/com/mx703/ntfyrestore) 覆盖请求匹配、停止后的处理、方法签名变化、重载和继承。[LSPosed 配置](app/src/main/resources/META-INF/xposed) 使用静态作用域，开启保护模式，关闭热重载。
