<p align="center">
  <img src="app/src/main/res/drawable-nodpi/festival_logo.png" alt="Taiko Pulse" width="460">
</p>

# Taiko Pulse

**简体中文** · [English](README.en.md) · [操作与开发笔记](docs/guide.zh-CN.md)

一款离线运行的 Android 触屏节奏游戏。导入自己的 TJA 谱面和音乐，在手机或平板上横屏演奏。结算条支持查看局部表现，自由练习支持按小节反复跟打。

**Android 10+** · Kotlin / Canvas / C++ · [下载 v1.2.0 APK](https://github.com/dong628/Taiko-Pulse/releases/download/v1.2.0/Taiko-Pulse-v1.2.0.apk) · [MITNC-1.1](LICENSE)

## 从《纸鸢》开始

启动后等待曲库索引完成，轻触进入模式选择。首次体验可以直接选择「通常模式」中的内置曲目《纸鸢 · Paper Kite》，四张谱面分别为 ★2、★4、★5、★7。菜单和试听版的鼓声跟随鬼谱，演奏时只播放伴奏，击打音效由游戏实时触发。

| 模式 | 玩法 |
| --- | --- |
| 通常模式 | 按难度和星级筛选曲目，查看个人最佳成绩。手动全连或全良后播放 FC 或 AP 动画。 |
| 自由练习 | 在平铺谱面上选择起止小节，循环跟打，或关闭伴奏逐音练手序。可切换等距与原谱间距。 |
| 段位道场 | 从本地有效的 `dan.json` 选择挑战。轨道下方显示累计与逐曲条件，曲间休息 5 秒，魂条延续。需自行导入段位包。 |

- **选曲筛选**　点「排序/筛选」或从右侧边缘左滑，统一设置排序、分类、文件夹和难度。点选立即更新右侧列表，左侧可切换全部谱面。
- **触控与校准**　设置中可编辑鼓面大小和位置，切换单鼓、双鼓或四分区，自动校准时每逢第四拍点击中央，共四次。画面偏移可手动调整。
- **流速与曲速**　流速改变音符的移动速度，曲速改变音乐和谱面的播放速度。同速以 TJA 头部 BPM 为基准，沿用流速倍率。MOD 还支持随机、翻转、全小音符、自动演奏与自动连打。
- **判定与血条**　默认良为 ±50 ms。严判收紧到 ±25.025 ms，并加入提前不可。可、不可血条可独立开启，各有 1、5、10、50、100 五档。耗尽时默认自动重开，也可选择结束或继续。
- **定位失误**　结算条的金、青、红分别表示该段全良、出现可、出现不可。左右拖选可查看局部判定统计。练习不会覆盖个人纪录。

## 语言和练习倒计时

在选曲页点齿轮，在「演奏设置」中点击「语言 · English」即可切换，选择会自动保存。曲名、作者和曲包自带的分类保留原文。

自由练习中的音乐跟打每轮都有三秒倒计时。每轮音乐用 0.5 秒淡入，倒计时期间轨道留空且不计分。倒计时结束后，音符从右侧滚入，按原曲节拍到达判定线。入场时间按流速另计。改变曲速后仍倒数三秒，曲首不足的部分用静音补齐。逐音手序练习不受影响。

## 离线档案与暂停

在模式选择页点用户名，或打开「设置 → 个人档案 · 统计」。用户名和徽章保存在本机。当前曲库按难度统计已通关、FC 和 AP 的谱面数，点难度可查看各星级。每张谱面只算一次，AP 计入 FC，FC 计入通关。段位合格后可在结算页或档案中佩戴徽章。

演奏时在 450 毫秒内连点两次暂停。暂停页只提供退出、重开和继续，切换到后台自动暂停。选曲时打开 MOD，点按流速、曲速图标切换档位，长按回退。

## 导入曲库

**推荐用电脑直接复制文件夹。** 单曲、分类曲包和整套曲库都可以一次拷入，无需开启 USB 调试。

1. 在手机或平板上启动一次 Taiko Pulse，等曲库索引完成后退出游戏。首次扫描会创建 `Songs` 文件夹。
2. 用 USB 数据线连接电脑，解锁设备，在 USB 通知里选择「文件传输」。在电脑的文件管理器中打开设备的**内部存储**，进入下面的目录。

   ```text
   Android/data/dev.taiko.app/files/Songs/
   ```

3. 在电脑上解压曲包，将整个曲目文件夹或分类文件夹复制到上面的目录。如果解压后已有一层 `Songs`，直接复制它**里面的内容**。游戏不会扫描放在这里的 ZIP 压缩包。
4. 复制完成后，彻底关闭并重新启动游戏。等标题页索引完成，进入「通常模式」搜索曲名。

### 支持的目录结构

下面三种放法可以混用。少量歌曲可以平铺，整理曲库时推荐一曲一文件夹，已有分类的曲包可以保留多层子目录。

```text
Songs/
├── Blue.tja
├── Blue.ogg
├── Sunrise/
│   ├── Sunrise.tja
│   └── music.ogg
└── MyPack/
    └── Pop/
        ├── box.def
        ├── Rain/
        │   ├── Rain.tja
        │   └── audio/
        │       └── rain.ogg
        └── Sky/
            ├── Sky.tja
            └── Sky.mp3
```

| 放法 | 谱面文件 | 谱面里的音频路径 |
| --- | --- | --- |
| 直接放在 `Songs` 下 | `Blue.tja` | `WAVE:Blue.ogg` |
| 一曲一文件夹 | `Sunrise/Sunrise.tja` | `WAVE:music.ogg` |
| 曲包内按分类分层 | `MyPack/Pop/Rain/Rain.tja` | `WAVE:audio/rain.ogg` |

- **找不到歌曲时**，先检查 `WAVE`。它从当前 `.tja` 所在的文件夹开始查找，音频可以在同目录或子目录中，不能用 `../` 引用上层文件。谱面和音频可以不同名，文件名和扩展名要与 `WAVE` 一致。
- **分类和段位文件**都是可选的。已有曲包请保留 `box.def`、`order.def`、`dan.def`、`dan.json` 和原有目录结构。自制谱可用 `GENRE` 标注分类。
- **电脑看不到 `Android/data` 时**，可以用「设置 → 导入歌曲」一次导入一首。一起选中一个 `.tja` 和同目录的音频，或选择仅含这一首歌的 ZIP。此方式请在 `WAVE` 中直接填写音频文件名。

请只导入有权使用的谱面和音频。

**备份提示**　卸载应用可能清除曲库、成绩和校准数据。使用不同签名构建的 APK 无法直接覆盖安装，请先保留曲包原件。

## 从源码构建

安装 JDK 17、Android SDK Platform 36、Build Tools 35.0.0、Platform Tools、NDK 27.0.12077973 和 CMake 3.22.1。配置 `JAVA_HOME` 和 `ANDROID_HOME`，将 `platform-tools` 加入 PATH。仓库提供 Gradle 8.13 Wrapper。

```bash
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n dev.taiko.app/.MainActivity
```

Windows 使用 `gradlew.bat`。若使用 Bash 辅助脚本，将 `env.sh.example` 复制为 `env.sh` 并按本机修改路径。构建无需外部曲库、音乐母带或开发者的签名。

## 实现与限制

演奏使用 Canvas 绘制，AAudio 播放击打音效，必要时回退至 SoundPool。刷新率和触控延迟取决于设备与音频输出。计分与魂条使用近似算法，部分 TJA 扩展和段位强制分支尚未支持。

设计参考了 [OpenTaiko](https://github.com/0auBSQ/OpenTaiko)、[OpenTaiko-Utils](https://github.com/OpenTaiko/OpenTaiko-Utils) 的谱面时间换算和 [AstroDX](https://github.com/2394425147/maipaddx) 的移动端选曲流程。项目独立开发，与上述项目及商业游戏厂商无隶属关系。

## 许可

项目原创内容采用 [MIT + No Capture License 1.1](LICENSE)（`LicenseRef-MITNC-1.1`）。源码公开，符合条件的使用者可以商用，受排除主体、用途和再分发条款约束。该许可不符合 OSI 的开源定义。完整条款以仓库中的英文许可原文为准。

Gradle Wrapper（`gradlew`、`gradlew.bat` 和 `gradle/wrapper/`）沿用 [Apache License 2.0](gradle/wrapper/LICENSE)。用户导入的曲目、谱面和图片由各自权利人保留权利。
