# Neva

Neva 是一款使用 **Wear Compose Material3** 制作的「小趣空间」非官方第三方客户端，专为 Wear OS 智能手表设计，同时兼容普通 Android 设备（含完整 Android 8.1 智能手表）。

> **开发预览版**：当前处于早期开发阶段，仅供尝鲜。请前往应用内「关于」页获取在线更新。

---

## 引用与致谢

本项目的 API 调用逻辑、接口结构与部分界面设计参考并移植自 **[Voltual/Pyrolysis](https://github.com/Voltual/Pyrolysis/)**（GitHub，现已归档）。感谢 Pyrolysis 项目作者此前的开源工作，为本项目奠定了基础。该项目归档后，Neva 在其基础上继续独立维护与演进。

---

## 应用摘要 / 功能

- **校园社区**：横向分页浏览最新帖子与「我的关注」；支持点赞、评论、回复、投币、浏览统计；可发布帖子、搜索帖子、删除自己的评论。
- **图片上传**：应用内置相册选择器（一行三列网格、多选、长按预览、顺序角标），发帖时按所选顺序上传图片。
- **应用广场**：对标 Pyrolysis「资源广场」，分类浏览应用、搜索应用、查看应用详情并下载安装。
- **账户体系**：小趣空间账号登录、个人资料、浏览历史、我点赞的帖子。
- **帖子详情**：正文与超链接、评论列表与相对时间、投币打赏、评论回复与删除。
- **主题与显示**：跟随系统取色（Monet 动态取色）或自定义种子色、显示大小调节、状态栏开关。
- **应用自更新**：从 GitHub Releases 检测新版本，下载校验（大小 / SHA-256 / 签名 / 包名）后安装。
- **开发者选项**：内置相册选择器与控件/动画测试入口，便于调试；包含崩溃兜底处理。

技术栈：Kotlin、Jetpack Compose / Wear Compose M3E、Ktor（OkHttp 引擎）、kotlinx.serialization、官方 Wear Navigation。

---

## 编译

环境要求：

- **JDK 17**（Kotlin `jvmTarget = 17`）
- **Android SDK**：`compileSdk = 37`、`minSdk = 26`、`targetSdk = 37`，并安装 Android Build Tools
- **Gradle Wrapper**：项目自带 Gradle 9.9.1（首次构建需联网下载发行版与依赖）

构建命令：

```bash
# Debug 包
./gradlew assembleDebug

# Release 包（签名后）
./gradlew assembleRelease
```

产物位置：

- Debug：`app/build/outputs/apk/debug/`
- Release：`app/build/outputs/apk/release/app-release.apk`

签名配置：Release 使用本地私有密钥，**凭据不入库**。请在项目根目录的 `local.properties` 中配置（或使用同名环境变量）：

```properties
neva.keystore.file=keystore/your-keystore.jks
neva.keystore.password=***
neva.keystore.alias=***
neva.keystore.keypassword=***
```

> `assembleRelease` 完成后会自动执行 `publishReleaseArtifact`，将 APK 以数字序号发布到构建产物目录并清理旧包。

---

## 许可证

本项目采用 **[GNU Affero General Public License v3.0 (AGPL-3.0)](LICENSE)** 开源协议。完整条款见仓库根目录的 `LICENSE` 文件。

---

## 小趣 API 使用声明

本项目调用「小趣空间」的公开 API 以实现第三方客户端功能。**我们反对、也不支持任何使用本 API 违反「小趣空间」使用协议的行为**，包括但不限于：批量刷取、垃圾信息、侵犯他人权益或破坏服务稳定运行等。使用者应自行遵守「小趣空间」的相关协议与当地法律法规。

若本项目或基于本项目的衍生版本被用于违反「小趣空间」使用协议，或「小趣空间」运营方提出正当要求，项目维护者**有权对本项目进行闭源处理**，包括但不限于：变更仓库可见性、停止分发、调整或终止开源授权，且不另行通知。

---

Neva 由 Nevkythera 开发维护，是「小趣空间」的非官方第三方客户端，与「小趣空间」官方无关联。
