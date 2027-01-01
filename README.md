# ntfy订阅通知恢复

清理后台后，即使 ntfy 的前台服务已重启，WebSocket 连接也可能未恢复。实测中，向同一主题连续发送的三条消息均在重新打开 ntfy 后才送达。

若订阅服务重启时缺少 `START` 指令，本模块会通过 LSPosed 补全启动请求，由 ntfy 重新建立订阅连接。

## 安装

需使用支持 libxposed API 102 的 LSPosed。

1. [下载并安装 APK](https://github.com/MX703DR/ntfy-restore/releases/latest)。
2. 在 LSPosed 中启用模块，作用域仅选择 **ntfy**（`io.heckel.ntfy`）。
3. 重启 ntfy，确认已为目标主题开启「实时推送」。

更新时覆盖安装新版 APK，重启 ntfy 后生效。

## 验证方法

从最近任务中移除 ntfy，使用另一台设备向已订阅的主题发送测试消息。检查系统通知栏中是否出现该消息，期间请勿打开 ntfy。

## 生效条件

模块仅在 `SubscriberService.onStartCommand()` 收到以下两类请求时补充 `START` 指令。

- `Intent` 为 `null`，常见于系统重建服务时。
- `Intent` 缺少 `action`，且与 ntfy 在 `onTaskRemoved()` 中构造的重启请求格式一致。

同一进程内，服务收到 `STOP` 后，模块暂停补全请求，直至服务再次收到显式 `START` 指令。

模块不会主动启动 ntfy。若系统禁止订阅服务重启，模块无法恢复订阅。

[查看日志](BUILDING.md#兼容性和日志) · [构建说明](BUILDING.md) · [反馈问题](https://github.com/MX703DR/ntfy-restore/issues)
