# 鸣潮日志解密 Android

这是根据桌面版 `鸣潮日志解密工具_v2.7.bat` 移植的原生 Android 应用。应用使用 Kotlin 与 Jetpack Compose 编写，所有检测和解密工作都在设备本地完成。

## 已实现

- 使用 Android 系统文件选择器导入 `.log` 文件
- 支持 Shizuku（推荐）或 Root 授权，授权后自动扫描游戏日志目录
- 一键切换国服、国际服、哔哩哔哩服，并自动选择最新的 `Client*.log`
- 读取前 128 KB 样本，判断日志为加密、明文、未知或空文件
- 使用与桌面工具相同的 `0xA5 / 0xEF` 字节映射解密
- 4 MB 分块流式处理，适合较大的日志文件
- 显示实时进度、速度、已处理大小和预计剩余时间
- 防止误解密明文文件，并允许用户确认后强制转换
- 通过系统“另存为”选择输出位置
- 解密完成后打开或分享日志
- 使用 Material 3 界面，Android 12 及以上支持 Material You 动态配色
- 支持深色/浅色主题，不申请网络权限和全盘存储权限

## 自动读取游戏日志

Android 11 及以上系统限制普通应用直接读取 `Android/data`。本应用提供两种只读授权方式：

- **Shizuku（推荐）**：安装并启动 Shizuku，在本应用中点击“授权 Shizuku”，允许后自动扫描。
- **Root**：已 Root 的设备可以点击“使用 Root”，在 Root 管理器中允许授权。

应用只允许特权服务读取下面三个目录中的 `Client*.log`，不会扫描其他目录：

```text
/storage/emulated/0/Android/data/com.kurogame.mingchao/files/UE4Game/Client/Client/Saved/Logs
/storage/emulated/0/Android/data/com.kurogame.wutheringwaves.global/files/UE4Game/Client/Client/Saved/Logs
/storage/emulated/0/Android/data/com.kurogame.mingchao.bilibili/files/UE4Game/Client/Client/Saved/Logs
```

未安装 Shizuku、设备没有 Root，或个别系统限制特权访问时，仍可使用“手动选择文件”从系统文件选择器导入日志。

### 使用步骤

1. 启动并进入一次《鸣潮》或 Wuthering Waves，确保游戏已经生成日志。
2. 启动 Shizuku，然后打开本应用并完成授权；Root 设备也可以改用 Root 授权。
3. 选择国服、国际服或哔哩哔哩服。应用会扫描对应目录，并默认读取最新日志。
4. 确认检测结果后点击解密，通过系统“另存为”选择输出位置。

## 构建

推荐使用 Android Studio 打开项目并等待 Gradle 同步完成，然后运行 `app` 配置。命令行构建：

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

调试 APK 将生成在：

```text
app/build/outputs/apk/debug/app-debug.apk
```

当前工程配置：

- Application ID：`com.yunxi.wuwalogdecoder`
- 最低系统：Android 8.0（API 26）
- 目标系统：Android 16（API 36）
- 应用版本：`1.1.0`

## 主要代码

- `core/WuWaLogCodec.kt`：状态检测、评分和字节转换
- `data/DocumentRepository.kt`：Android 文档读写及流式解密
- `privilege/PrivilegedAccessManager.kt`：Shizuku UserService 与 Root 只读访问
- `privilege/GameLogModels.kt`：服务器目录映射及路径白名单
- `ui/DecoderViewModel.kt`：任务状态、取消和错误处理
- `ui/DecoderScreen.kt`：Compose 手机界面
