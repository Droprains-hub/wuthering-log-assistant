# 鸣潮日志助手 Android

这是根据桌面版 `鸣潮日志解密工具_v2.7.bat` 移植的原生 Android 应用。应用使用 Kotlin 与 Jetpack Compose 编写，所有检测和解密工作都在设备本地完成。

## 已实现

- 使用 Android 系统文件选择器导入 `.log` 文件
- 支持 Shizuku（推荐）或 Root 授权，授权后自动扫描游戏日志目录
- 自动探测国服、国际服、哔哩哔哩服，记住上次选择，并选择最新的 `Client*.log`
- 主页只显示当前日志；全部日志使用可搜索的虚拟列表，日志很多时也不会拉长页面
- 使用主页、日志、设置三栏底部导航；采用大标题、渐变状态卡和分组圆角列表
- 日志页支持全部、今天、昨天、近 3 天和近 7 天筛选，并可按时间或大小升降序排列
- 支持多选并批量解密加密日志，明文或无法识别的文件会安全跳过
- 主页保存解密记录，可单独删除记录，或同时删除对应输出文件
- 输出文件名自动加入服务器与处理时间，减少同名文件混淆
- 固定读取扫描时记录的日志长度，避免游戏后续写入混入本次输出
- Root 命令具备总超时、并发输出读取和输出大小限制，避免授权进程卡死
- 读取前 128 KB 样本，判断日志为加密、明文、未知或空文件
- 使用与桌面工具相同的 `0xA5 / 0xEF` 字节映射解密
- 4 MB 分块流式处理，适合较大的日志文件
- 显示实时进度、速度、已处理大小和预计剩余时间
- 防止误解密明文文件，并允许用户确认后强制转换
- 解密结果默认保存到 `/storage/emulated/0/Download/Wuwa Log/`，也可在设置中选择其他目录
- 解密完成后打开或分享日志
- 使用 Material 3 界面，Android 12 及以上支持 Material You 动态配色
- 支持跟随系统、浅色和深色主题，并使用新版日志波形应用图标
- 支持在应用内切换系统语言、简体中文和英文
- 首次启动需阅读 30 秒使用说明并输入确认文本；拒绝协议将退出应用
- 关于信息合并在设置页，可跳转作者哔哩哔哩主页与 QQ 群
- 支持深色/浅色主题，不申请全盘存储权限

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
3. 应用会自动探测三个服务器；也可以手动切换服务器并刷新。
4. 确认检测结果后点击“解密并保存”，结果会自动写入 `Download/Wuwa Log`。

## 构建

推荐使用 Android Studio 打开项目并等待 Gradle 同步完成，然后运行 `app` 配置。命令行构建：

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

调试 APK 将生成在：

```text
app/build/outputs/apk/debug/app-debug.apk
```

构建正式签名版本前，在项目根目录创建被 Git 忽略的 `keystore.properties`：

```properties
storeFile=signing/wuwalog-release.p12
storePassword=本地密码
keyAlias=wuwalog
keyPassword=本地密码
```

也可以通过 `WUWA_RELEASE_STORE_FILE`、`WUWA_RELEASE_STORE_PASSWORD`、`WUWA_RELEASE_KEY_ALIAS` 和 `WUWA_RELEASE_KEY_PASSWORD` 环境变量提供签名配置。`tools/KeyContainerConverter.java` 可将项目所有者提供的旧版 `.key` 容器转换为 PKCS#12；密钥、密码和 `signing/` 目录均被 `.gitignore` 排除。

当前工程配置：

- Application ID：`com.wuwalogdecoder`
- 最低系统：Android 8.0（API 26）
- 目标系统：Android 16（API 36）
- 应用版本：`1.0`

## 主要代码

- `core/WuWaLogCodec.kt`：状态检测、评分和字节转换
- `data/DocumentRepository.kt`：Android 文档读写及流式解密
- `privilege/PrivilegedAccessManager.kt`：Shizuku UserService 与 Root 只读访问
- `privilege/RootCommandExecutor.kt`：Root 命令总超时与防死锁输出读取
- `privilege/GameLogModels.kt`：服务器目录映射及路径白名单
- `ui/ServerDetectionPolicy.kt`：三服自动选择策略
- `ui/DecoderViewModel.kt`：任务状态、取消和错误处理
- `ui/DecoderScreen.kt`：Compose 手机界面
