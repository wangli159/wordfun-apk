#!/bin/bash
cd "$(dirname "$0")" || exit 1

echo "=================================================="
echo "  WordFun  -  one-click APK builder"
echo "=================================================="
echo

# 1) JDK：优先用 Android Studio 自带的
JH="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
if [ ! -x "$JH/bin/javac" ]; then
  JH="$(/usr/libexec/java_home -v 17 2>/dev/null)"
fi
if [ -z "$JH" ] || [ ! -x "$JH/bin/javac" ]; then
  echo "[!] 没有找到 JDK。请先安装 Android Studio：https://developer.android.com/studio"
  echo "    装好后再双击本文件。"
  echo
  read -n 1 -s -r -p "按任意键退出..."
  exit 1
fi
export JAVA_HOME="$JH"
echo "[1/3] JDK  : $JAVA_HOME"

# 2) Android SDK
if [ -z "$ANDROID_HOME" ] && [ -d "$HOME/Library/Android/sdk/platforms" ]; then
  export ANDROID_HOME="$HOME/Library/Android/sdk"
  export ANDROID_SDK_ROOT="$ANDROID_HOME"
fi
if [ -n "$ANDROID_HOME" ]; then
  echo "[2/3] SDK  : $ANDROID_HOME"
else
  echo "[2/3] SDK  : auto-detect by Gradle"
fi

# 3) 编译
echo "[3/3] 开始编译。首次会下载 Gradle，可能需要 5~15 分钟，请不要关闭窗口。"
echo
chmod +x ./gradlew 2>/dev/null
./gradlew assembleDebug --no-daemon
if [ $? -ne 0 ]; then
  echo
  echo "=================================================="
  echo "  [X] 编译失败"
  echo "  1. 看上面红色的报错行"
  echo "  2. 若提示下载 gradle-8.7-bin.zip 失败，打开"
  echo "     gradle/wrapper/gradle-wrapper.properties，把 distributionUrl"
  echo "     换成文件里已经写好的镜像那一行，再双击本文件"
  echo "  3. 若提示 Android SDK Platform 34 not found，"
  echo "     打开一次 Android Studio 并把 SDK 34 装上"
  echo "  4. 其它报错，把红色几行发给助手"
  echo "=================================================="
  read -n 1 -s -r -p "按任意键退出..."
  exit 1
fi

APK="app/build/outputs/apk/debug/app-debug.apk"
if [ ! -f "$APK" ]; then
  echo "[X] 没有找到 $APK"
  read -n 1 -s -r -p "按任意键退出..."
  exit 1
fi

echo
echo "=================================================="
echo "  [OK] 安装包已生成："
echo "  $PWD/$APK"
cp "$APK" "$HOME/Desktop/WordFun.apk" 2>/dev/null && echo "       已复制到桌面：WordFun.apk"
echo
echo "  把 apk 传到手机/平板，点开安装即可。"
echo "=================================================="
open "$PWD/app/build/outputs/apk/debug" 2>/dev/null
read -n 1 -s -r -p "按任意键退出..."
