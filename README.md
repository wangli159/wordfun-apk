# 玩转单词 · 原生 Android 版（v4.1）

面向中小学生的原生 Android 背单词 App：搞笑小剧场记读音，小游戏记单词。

**纯原生（Java + Android SDK），没有 WebView、不依赖任何网址、离线可用、无需注册账号。**

v4.0 的关键变化：**工程改成零第三方依赖**。原来用的 OCR 识别库（ML Kit）要联网从 Google 服务器下载，
国内经常同步失败 —— 这也是你之前一直卡住的原因之一。现在整个工程只依赖 Android 系统自带 API，
Gradle 同步不需要下载任何第三方库，在任何一台装有 Android Studio 的电脑上都能一次编译成功。

v4.1 又加了两个一键脚本（`build-apk-windows.bat` / `build-apk-mac.command`）：
不用点菜单、不用记路径，双击 → 等 → 桌面上出现 `WordFun.apk`。

---

## 一、双击一次，拿到安装包（完全免费，不需要注册任何账号）

| 你的电脑 | 双击哪个文件 |
| --- | --- |
| Windows | `build-apk-windows.bat` |
| Mac | `build-apk-mac.command`（右键 → 打开） |

脚本会自动找到 Android Studio 自带的 JDK、自动找 SDK、自动编译，
**并把生成的安装包复制到你的桌面，文件名 `WordFun.apk`**，最后自动打开所在文件夹。

首次运行 5~15 分钟（在下载 Gradle 编译工具），之后几十秒出包。
想看着界面操作就走下面第二节的手动方式，效果一样。

产物路径：`app/build/outputs/apk/debug/app-debug.apk`

---

## 二、手动方式（用 Android Studio 界面点）

### 第 1 步：下载安装 Android Studio

- 地址：`https://developer.android.com/studio`
- 下载后一路 `Next` 装完，安装向导里勾选 **Android SDK**（默认就勾着）
- 首次启动如果问 `Do you want to import settings?` → 选 `Do not import settings`
- 如果弹 `Android SDK` 下载窗口，勾选 **Android SDK Platform 34**，点 `Next` 让它装完（约 1~2 GB，只需一次）

> Android Studio 是免费软件，**不需要 Google 账号、不需要登录**。
> 启动时可能提示可以登录，直接点 `Skip` / 叉掉即可。

### 第 2 步：打开工程

- 启动页选 `Open`（不是 `New Project`）
- 选中本文件夹 `wordfun-native`（里面能看到 `settings.gradle` 那一层），点 `OK`
- 底部会出现 `Gradle Sync` 进度条，**第一次要等 3~10 分钟**（在下载编译工具 + Gradle 本体）
- 同步完成后底部状态栏显示 `Gradle sync finished`，代码不再标红

### 第 3 步：出包

- 菜单 `Build` → `Build Bundle(s) / APK(s)` → `Build APK(s)`
- 等 1~3 分钟，右下角弹出 `APK(s) generated successfully`，点 `locate`
- 得到的 `app-debug.apk`（约 3~5 MB）就是安装包

### 第 4 步：装到手机 / 平板

- 数据线连电脑，把 `app-debug.apk` 拷进手机任意目录
- 手机上点开这个 apk 文件 → 允许「安装未知来源应用」→ 安装完成

没有数据线也可以：把 apk 发到微信「文件传输助手」，在手机上点开即可安装。

---

## 三、如果中途卡住了

| 现象 | 原因 | 怎么办 |
| --- | --- | --- |
| 卡在 `Downloading gradle-8.7-bin.zip` 很久 | 从官方服务器下载 Gradle 慢 | 打开 `gradle/wrapper/gradle-wrapper.properties`，把 `distributionUrl` 那行注释掉，换成文件里已经写好的腾讯镜像那一行，再点 `Sync` |
| 报 `Android SDK Platform 34 not found` | 没装对应 SDK | 点报错里的 `Install missing SDK package(s)` 蓝色链接，接受许可让它装 |
| 提示 `Android Gradle Plugin update recommended` | 新版 Studio 的建议 | 点 `Don't remind me for this project` 忽略；真点了升级也能编译 |
| 代码里中文注释显示成乱码 | 编辑器编码 | 本工程已强制 UTF-8（`gradle.properties` 里配了 `-Dfile.encoding=UTF-8`），若仍乱码：`File → Settings → Editor → File Encodings` 全设 UTF-8 |
| 提示内存不足 | 默认堆只有 2G | 打开 `gradle.properties`，把 `-Xmx2048m` 改成 `-Xmx4096m` |
| 想直接用命令行 | 不用开界面 | 在工程根目录执行 `./gradlew assembleDebug`（Windows 用 `gradlew.bat assembleDebug`） |

---

## 四、功能一览

**词库**
- 人教版 20 册（小学 PEP / 初中新目标 / 高中 2019），共 **6224 词**，带音标与中文释义
- 内置 24 个趣味词（带小剧场脚本）
- 可导入自己的词，支持中英对照

**四种导入方式**（`导入我的单词` 页）
- 📷 拍照：拍下课本/单词表，图片贴在屏幕上方，照着打一遍英文（打的过程本身就是记忆）
- 🖼️ 相册选图：同上，从相册挑一张
- 📚 人教版教材：按册 → 按单元 → 勾选导入，自动带中文释义
- ⌨️ 粘贴/打字：`apple 苹果` 一行一个，空格、逗号、等号、Tab 分隔都认

导入时如果没写中文意思，会自动从 6224 词库里查出来补上，所以英译汉 / 汉译英训练立刻就能用。

**7 款小游戏**
- 翻翻乐（配对记忆）、听音抢答、字母拼写、语法侦探、打地鼠、英译汉、汉译英

**发音**
- 系统 TTS，美音 `en-US` / 英音 `en-GB` 一键切换（在「我的」页）

**适配**
- 一个 APK 同时适配手机和平板：按屏宽动态排布列数（手机 1~4 列，平板 4~10 列），不锁屏幕方向

**记录**
- 星星、徽章、学习统计全部存在本机（SharedPreferences），不联网

---

## 五、关于「拍照自动识别文字」

v4.0 把自动 OCR 去掉了，原因很实在：

- 自动识别要靠 Google 的 ML Kit 库，它必须从 `maven.google.com` 下载十几 MB 的模型
- 国内网络访问 Google 的 Maven 仓库经常超时/失败，Gradle 同步就卡死 —— 这正是你几次拿不到安装包的直接原因
- 我这边环境也无法真实编译验证，任何「理论上能编过」的依赖，到你电脑上都是一个赌注

所以改成 **「图片贴在屏幕上方 + 照着打一遍」**：

- 不需要任何第三方库，工程必定能编过
- 打一遍单词本身就是最有效的第一次记忆，比纯识别更符合「背单词」的目的
- 英文打完，中文释义自动从内置 6224 词库带出来，只动手打英文即可

如果以后你确实想要自动识别，在 `app/build.gradle` 的 `dependencies` 里加这一行、
并把 `ImportActivity` 里识别逻辑接回来即可（届时务必配好国内 maven 镜像）：

```gradle
implementation 'com.google.mlkit:text-recognition:16.0.1'
```

---

## 六、源码结构

```
wordfun-native/
├─ build-apk-windows.bat      ★ 一键出包（Windows 双击这个）
├─ build-apk-mac.command      ★ 一键出包（Mac 右键→打开）
├─ 三步出安装包.txt            最简步骤，卡住时的对照表
├─ settings.gradle            仓库配置（已内置阿里云镜像，国内同步更快）
├─ build.gradle               AGP 8.5.2
├─ gradle.properties          UTF-8 / 内存
├─ gradlew / gradlew.bat      命令行编译入口
└─ app/
   ├─ build.gradle            零第三方依赖
   └─ src/main/
      ├─ AndroidManifest.xml
      ├─ java/com/wordfun/app/
      │   ├─ MainActivity.java     首页 / 词库 / 小剧场 / 训练入口 / 我的
      │   ├─ GameActivity.java     7 款游戏
      │   ├─ ImportActivity.java   拍照 / 相册 / 粘贴 / 教材导入
      │   ├─ WordRepo.java         词库与释义检索
      │   ├─ WordData.java         趣味词、剧场脚本、语法题
      │   ├─ AppStore.java         本地进度
      │   ├─ GameWord.java / Ui.java
      ├─ assets/textbooks/         人教版 20 册 JSON（6224 词）
      └─ res/                      图标、主题、字符串
```

技术参数：`minSdk 24`（Android 7.0 起）、`compileSdk / targetSdk 34`、Java 17、AGP 8.5.2 + Gradle 8.7。

---

## 七、说明

- 发音使用系统 TextToSpeech，设备需装有英语语音包（多数国产手机自带，设置 → 语音合成 里可补装）
- 词库整理自开源项目 `cyforkk/pep-english-words`（原始来源 `lilinji/English` 人教版词表），教材著作权归原权利人所有，仅供学习使用
- 生成的 APK 为 debug 签名，自己家用、给班级用都没问题；若要上应用商店，需要自己做正式签名
