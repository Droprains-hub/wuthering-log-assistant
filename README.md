# 鸣潮日志助手（Wuthering Log Assistant）

鸣潮日志助手是用 Kotlin 和 Jetpack Compose 编写的 Android 工具，用于在设备上读取《鸣潮》Client 日志，将支持的编码日志转换为可读文本。可以手动导入文件，也可以授权 Shizuku 或 Root 后读取已安装区服的日志目录。

[源码发布](https://github.com/Droprains-hub/wuthering-log-assistant/releases) · [问题反馈](https://github.com/Droprains-hub/wuthering-log-assistant/issues)

## 版本与支持范围

| 项目 | 说明 |
| --- | --- |
| 当前版本 | `v1.2.0`（`versionCode 3`） |
| 应用包名 | `com.wuwalogdecoder` |
| Android 系统 | Android 8.0（API 26）及以上，目标 Android 16（API 36） |
| 界面 | 简体中文和英语，支持跟随系统、浅色和深色主题 |
| GitHub Release | GitHub 生成的源码 ZIP 和 TAR.GZ |

| 游戏区服 | 游戏包名 |
| --- | --- |
| 国服官服 | `com.kurogame.mingchao` |
| 哔哩哔哩服 | `com.kurogame.mingchao.bilibili` |
| 国际服 | `com.kurogame.wutheringwaves.global` |

## 如何使用

### 手动导入

1. 打开助手并通过系统文件选择器选取已导出的 Client 日志。
2. 查看文件状态。对于检测为支持格式的编码日志，选择「解密并保存」。
3. 在系统文件管理器或助手的解密记录中查看输出。默认位置为 `Download/Wuwa Log/`，也可在设置中指定目录。

手动导入适用于已有的日志副本，通过 Android 的文档授权读取所选文件。输出为新建的 `*_readable.log`，包含区服或手动导入标记以及生成时间。

### 自动读取游戏日志

1. 在手机上启动 Shizuku，或准备可授予助手 Root 权限的设备。
2. 在助手首页选择对应权限方式并授权。
3. 在「日志」页选择已安装的区服，刷新列表，并按日期找到目标日志。
4. 选取单个日志查看检测状态，也可多选后批量处理。批量模式会跳过明文和无法识别的文件。

自动读取只针对支持区服的游戏日志目录。应用可以从本机记录中打开已保存结果，用户也可以分享文件或选择清理记录与对应输出。

## 权限、存储与隐私

| 场景 | 使用方式 |
| --- | --- |
| 手动选择文件 | 使用系统文档选择器，仅访问用户选中的文件。 |
| 读取游戏目录 | 通过已授权的 Shizuku 或 Root 访问对应区服的日志目录。 |
| 保存可读日志 | 将新文件保存到下载目录或用户授权的输出目录。Android 8–9 在使用默认下载目录时可能要求存储权限。 |
| 分享与问题反馈 | 应用在本机完成检测和转换。主动分享时，输出会交给用户选定的应用。提交日志片段前请先清除账号、设备标识、路径、地址和令牌。 |

## 从源码构建

准备 JDK 17 或 21、Android SDK Platform 36。项目使用 Android Gradle Plugin 8.13.2、Gradle 8.13 和项目自带的 Gradle Wrapper。用 Android Studio 打开仓库根目录即可同步，或在本机设置 `local.properties` 中的 SDK 路径。

在 Windows 上从仓库根目录运行：

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :app:lintDebug
.\gradlew.bat :app:assembleDebug
```

在 Linux 或 macOS 上，用 `bash ./gradlew` 执行同一组任务。Debug 构建产物在本机 `app/build/outputs/apk/debug/`。GitHub Actions 运行单元测试、Android 测试源码编译、Lint 和 Debug 构建检查。

## 项目结构

| 路径 | 内容 |
| --- | --- |
| `app/src/main/java/com/wuwalogdecoder/core/` | 日志格式检测与流式转换 |
| `app/src/main/java/com/wuwalogdecoder/data/` | 文件读写、输出命名、目录偏好与解密记录 |
| `app/src/main/java/com/wuwalogdecoder/privilege/` | Shizuku 和 Root 文件访问、区服目录识别 |
| `app/src/main/java/com/wuwalogdecoder/ui/` | 主页、日志列表、设置和状态管理 |
| `app/src/main/res/` | 界面文本、主题和应用图标 |
| `app/src/test/`、`app/src/androidTest/` | JVM 单元测试与 Android 界面测试 |

## 常见问题

- **日志列表为空**。确认安装了所选区服并已产生 Client 日志，然后检查 Shizuku 或 Root 授权。已有日志副本时，也可以直接用文件选择器导入。
- **文件被判定为明文或无法识别**。明文可用文本编辑器打开。游戏更新后可能出现工具暂未识别的格式，反馈时请提供游戏版本和经过脱敏的最小片段。
- **无法保存到指定目录**。在设置里重新授权输出目录，或切换回默认下载目录后重试。

反馈问题时请提供助手版本、Android 版本、游戏区服、访问方式和复现步骤。
