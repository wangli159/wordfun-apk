# 玩转单词 · 原生 Android 版（v6.0）

中小学生背单词 App。**纯原生 Android（Java + 系统控件），没有 WebView，不联网，装完就能用。**

---

## 一、v6.0 改了什么（对应你提的九件事）

| 你提的问题 | 这一版的处理 |
| --- | --- |
| 语法小侦探选对选错都要读整句 | 公布答案后**无论对错都从头朗读整句**，整句显示在卡片里，点一下可重听；下一题延到 5.6 秒，等句子读完 |
| 听写小达人要填空，不要写全词 | 改成**挖空听写**：首字母和部分字母给出，其余变 `_`，只填空着的字母即可。同一个词再次出现会**换一批空位**（`lastMask` 记录上次样式），位置不同才记得住 |
| 打地鼠没有动画 | 重写成真正的打地鼠：深色洞口 + 地鼠**从洞里弹出来**（回弹动画），敲中时锤子 🔨 飞出、地鼠被打飞旋转；敲错地鼠左右发抖 |
| 所有游戏字要大一点 | 题目字号整体上调（选项 15→20、单词 28→34、卡片文字 13→16 等），按钮高度 52→62dp，平板手机都不挤 |
| 答对答错要有提示音 | 新增 `assets/fx/*.wav` + `Fx.java`（SoundPool）：答对是上行「叮—咚—叮」，答错是下行低音，通关有胜利音；11 款游戏全部接上 |
| 小剧场要像视频 | 升级成**动画短剧**：角色从侧边弹入（回弹+旋转）、字幕淡入、撒花装饰飞起、进度点、**进入即自动播放**，每幕配真人发音；带 ▶/⏮/⏭/🔁/🐢跟读三遍 |
| 要单词查询 | 新增「🔍 单词查询」独立页面：读音（美/英/慢读）、音标、中文意思、例句（可朗读）、拆词公式、出处册次，还能一键加进我的词库；支持边打字边联想、最近查询 |
| 词汇量要加到托福 | 新增**托福核心词汇 3278 词**（原始 4516 条，和教材重复 1238 条已去重），带音标和中文释义；词库总量 **10370 词 / 29 册** |
| 英译汉选对选错都要读音 | 答完**必定朗读正确单词**，答错还会再读一遍；答对答错都配提示音 |

## 二、发音不再依赖手机

### 之前为什么没声音

原先是调用手机系统的「文字转语音」（TTS）。**国产手机大多只装了中文音库**，
一旦请求英语发音，系统返回 `LANG_MISSING_DATA` —— 代码拿不到声音，就一个字也读不出来。
这不是 Bug，是手机上根本没有那份英语语音数据。

### 现在怎么做的

**把语音直接打包进 APK。**

- 主包 `voice.zip`：教材 + 内置词 + 例句 + 语法整句，美式 / 英式各一套，共 **10796 条**
- 补丁包 `voice2.zip`：托福新增 3278 词的美式发音（选英式时自动回退到美式）
- 两个包一起打进 APK，**首次启动在后台解压到 App 私有目录**（约 10~15 秒）
- 运行时用 `MediaPlayer` 播放本地 ogg 文件，**全程离线，与手机语音库无关**

音频命名规则（Java 端与打包脚本必须一致）：

```
key  = 文本去首尾空格后转小写
name = (美式 ? "us_" : "gb_") + crc32(key) 的 8 位十六进制 + ".ogg"
```

三级兜底，保证一定有声音：

1. 内置语音包（主力）
2. 手机系统 TTS（只用于用户自己新造、包里没有的词）
3. 都不行时，把原因写在「我的 → 语音状态」里，不再无声无息

---

## 三、拆词记忆法 + 拆词小工匠

长单词难记，是因为它被当成一串没意义的字母。拆成「前缀 + 词干 + 后缀」后，
要记的东西从 N 个字母变成 2~3 块**有含义**的部件。

`WordBreak.java` 内置三张表：常见复合词（50 个）、前缀（30 个）、后缀（30 个），
再加约 120 个高频词干释义。实际效果：

| 单词 | 拆解 |
| --- | --- |
| unhappy | un（不）+ happy（快乐） |
| teacher | teach（教）+ er（…的人） |
| carefully | care（关心）+ ful（充满）+ ly（地） |
| weekend | week（周）+ end（结束） |
| computer | comput + er（拆不出词缀就按字母分块） |

首页「🧠 单词记忆方法」里讲了四种方法（拆词法 / 分块法 / 拼读法 / 画面法），
并有一个「拿我的词现场拆一个」按钮。

**新游戏「✂️ 拆词小工匠」**：屏幕给一个单词，下方把零件打乱，
按正确顺序点回去。拼对了显示算式 `un + happy = unhappy` 和中文提示，并读整词发音。

---

## 四、功能一览

- **词库**：人教精通版 8 册 + PEP 20 册 + 托福 1 册，共 29 册 10370 词条（内置 JSON，离线）
- **11 款小游戏**：记忆翻翻乐 / 听音抢答 / 字母拼拼乐 / 语法小侦探 / 单词打地鼠 /
  英译汉 / 汉译英 / 闪电记忆 / 单词炸弹 / 听写小达人 / 拆词小工匠
- **发音**：内置离线语音包，美式 / 英式一键切换
- **导入**：拍照自动识别 / 相册自动识别 / 文件（txt、csv）/ 教材挑选（全选、反选、一键整单元）/ 粘贴
- **全局通用**：导入一次，所有游戏与训练自动使用这批词
- **针对性训练**：独立入口，可单独设置训练词汇和训练句子
- **语法小侦探**：答完显示完整句子并整句朗读
- **每局词数**：5 / 8 / 10 / 15 / 20 可调，游戏里点状态行就能改
- **平板 / 手机**：`screenWidthDp >= 600` 自动切 4 列布局

---

## 五、自己编译（需要时才用）

现成安装包已经给过了，一般不需要自己编。要用 Android Studio 重新出包时：

1. 装 Android Studio（免费，不用注册）
2. Open 选中本文件夹
3. `Build → Build Bundle(s) / APK(s) → Build APK(s)`
4. 产物在 `app/build/outputs/apk/debug/app-debug.apk`

**注意**：`app/src/main/assets/voice.zip` 有 45 MB，不在 git 里（超过 GitHub 单文件 API 上限），
构建时由 `.github/workflows/build-apk.yml` 自动从 Release 下载：

```
https://github.com/wangli159/wordfun-apk/releases/download/voice-pack-v2/voice.zip（托福包 voice-pack-v3/voice2.zip）
```

本地编译前先把该文件下载放到 `app/src/main/assets/voice.zip`，否则 App 能编译但不会发音
（会自动退回系统 TTS）。

---

## 六、构建配置

```gradle
compileSdk 34          // AGP 8.5.2 不支持 35
minSdk 24              // Android 7.0+
targetSdk 34
versionCode 8
versionName "6.0"
abiFilters 'arm64-v8a', 'armeabi-v7a'   // 砍掉模拟器用的 x86 原生库，省 21 MB
```

**唯一的外部依赖**：`com.google.mlkit:text-recognition:16.0.0`（离线文字识别）。
它的原生库有 4 种 CPU 架构，靠 `abiFilters` 只保留手机平板在用的两种 ARM。

`androidResources { noCompress 'zip', 'ogg' }` —— 语音包本身就是压缩格式，避免二次压缩浪费时间。

---

## 七、目录

```
wordfun-native/
├─ app/src/main/java/com/wordfun/app/
│   ├─ MainActivity.java    首页 / 词库 / 小剧场 / 我的 / 记忆方法
│   ├─ GameActivity.java    11 款小游戏
│   ├─ ImportActivity.java  拍照/相册 OCR、文件、教材、粘贴 导入
│   ├─ TrainActivity.java   针对性训练独立入口
│   ├─ Speaker.java         三级发音策略
│   ├─ VoicePack.java       内置语音包解压与播放
│   ├─ WordBreak.java       拆词记忆法
│   ├─ WordRepo.java        词库加载与导入
│   ├─ WordData.java        内置词 语法题 游戏定义
│   ├─ Ui.java              控件工具
│   ├─ AppStore.java        SharedPreferences 封装
│   └─ GameWord.java        统一词条结构
├─ app/src/main/assets/
│   ├─ textbooks/*.json     精通版 8 册 + PEP 20 册词库
│   └─ voice.zip            离线语音包（构建时外挂，见上）
└─ tools/gen_voice.py       语音包生成脚本
```

---

## 八、语音包怎么重新生成

改了词库或想换音色时：

```bash
pip install edge-tts
VOICE_ACCENT=us python tools/gen_voice.py    # 美式 en-US-AriaNeural
VOICE_ACCENT=gb python tools/gen_voice.py    # 英式 en-GB-SoniaNeural
```

脚本会从教材 JSON、`WordData.java` 自动收集全部文本，合成后转 opus（24 kbps）并打包。
GitHub Actions 里由 `.github/workflows/gen-voice.yml` 双音色并行执行，约 10 分钟。
