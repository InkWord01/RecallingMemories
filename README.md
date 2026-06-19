# 拾忆 RecallingMemories

一款极简、轻量的 Android 端"当下"记录工具。通过快速绑定多媒体与时空环境，帮用户留住一瞬间的想法。

## 功能特性

### 核心功能
- **极速记录**：打开即写，不打断思绪
- **多维还原**：文字 + 照片 + 语音 + 人物 + 地点 + 时间
- **时空锚点**：自动记录时间、地点，还原当下语境
- **情绪标签**：5 种情绪选项，记录此刻心情
- **标签系统**：自定义标签，方便分类管理

### 记忆重现
- **时间轴**：按时间分组展示，回忆一目了然
- **智能搜索**：全文检索，快速找到目标记忆
- **那年今日**：查看历史上的今天，重温回忆
- **地图足迹**：在地图上查看所有记录位置

### 分享输出
- **精美卡片**：3 种模板（极简/拍立得/卡纸），一键生成分享图片
- **系统分享**：支持分享到微信、QQ、微博等任意 App
- **数据导出**：支持 Markdown 和 PDF 导出

### 其他功能
- **桌面小组件**：快速记录入口，不打断思绪
- **语音转文字**：长按录音自动转文字
- **云同步**：支持 WebDAV 同步（规划中）

## 技术栈

- **开发语言**：Kotlin
- **UI 框架**：Jetpack Compose
- **架构模式**：MVVM + Clean Architecture
- **数据库**：Room Database
- **依赖注入**：Hilt
- **异步处理**：Coroutines + Flow
- **图片加载**：Coil
- **桌面组件**：Glance

## 项目结构

```
app/src/main/java/com/recallingmemories/
├── data/              # 数据层
│   ├── db/           # Room 数据库
│   ├── model/        # 数据模型
│   └── repository/   # 数据仓库
├── domain/            # 领域层
│   ├── model/        # 领域模型
│   ├── usecase/      # 用例
│   └── mapper/       # 数据映射
├── ui/                # 表现层
│   ├── record/       # 记录页面
│   ├── timeline/     # 时间轴
│   ├── map/          # 地图
│   ├── search/       # 搜索
│   ├── share/        # 分享
│   ├── profile/      # 个人中心
│   ├── settings/     # 设置
│   └── component/    # 通用组件
├── service/           # 服务层
├── widget/            # 桌面小组件
├── worker/            # 后台任务
├── di/                # 依赖注入
└── wxapi/             # 微信 SDK
```

## 构建说明

### 环境要求
- Android Studio Hedgehog 或更高版本
- JDK 17
- Android SDK 34
- Gradle 8.2+

### 构建步骤
```bash
# 克隆项目
git clone <repository-url>

# 进入项目目录
cd RecallingMemoriesAndroid

# 构建 Debug APK
./gradlew assembleDebug

# APK 输出路径
# app/build/outputs/apk/debug/app-debug.apk
```

## 版本历史

### v0.1.0 (Build 1) - 2026-06-19
**首个版本，完成核心功能闭环**

#### 新增功能
- 极速记录引擎（文字、语音、照片）
- 时空锚点自动获取（时间 + 地点）
- 情绪标签系统（5 种情绪选项）
- 自定义标签系统
- 时间轴瀑布流展示
- 智能搜索（全文检索）
- 精美卡片生成（3 种模板）
- 系统分享面板集成
- 桌面小组件（快速记录 + 那年今日）
- Markdown/PDF 数据导出
- 那年今日功能
- 人物管理
- 通知设置
- 云同步设置界面
- 数据导出界面
- 操作手册
- 关于页面

#### 技术改进
- 运行时权限请求处理
- WorkManager 后台任务集成
- Glance 桌面小组件

---

## 许可证

本项目为开源项目，仅供学习和研究使用。

## 联系方式

- 作者：zizhi（字之）
- 邮箱：[待添加]

---

*拾忆，留住每一个值得被记住的瞬间。*
