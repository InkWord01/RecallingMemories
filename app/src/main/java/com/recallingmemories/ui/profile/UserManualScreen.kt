package com.recallingmemories.ui.profile

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserManualScreen(onBackClick: () -> Unit = {}) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("操作手册") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // 快速开始
            ManualSection(
                title = "快速开始",
                content = """
                    1. 打开拾忆 App
                    2. 在输入框中写下此刻的想法
                    3. 点击「保存」按钮
                    4. 完成！您的第一条记忆已保存
                """.trimIndent()
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

            // 记录文字
            ManualSection(
                title = "记录文字",
                content = """
                    · 打开 App 即可开始输入
                    · 支持中英文输入
                    · 可以随时编辑和删除
                    · 文字长度无限制
                """.trimIndent()
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

            // 添加照片
            ManualSection(
                title = "添加照片",
                content = """
                    1. 点击底部工具栏的「+」按钮
                    2. 选择「照片」选项
                    3. 从相册选择或拍摄新照片
                    4. 照片会自动关联到当前记录
                """.trimIndent()
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

            // 语音输入
            ManualSection(
                title = "语音输入",
                content = """
                    1. 点击底部工具栏的麦克风图标
                    2. 开始说话，App 会自动识别
                    3. 说完后点击停止按钮
                    4. 识别结果会自动填入输入框
                """.trimIndent()
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

            // 添加人物
            ManualSection(
                title = "添加人物",
                content = """
                    1. 点击底部工具栏的人物图标
                    2. 在弹出的对话框中选择人物
                    3. 可以选择多个同行的人
                    4. 人物信息会保存到记忆中
                """.trimIndent()
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

            // 情绪标签
            ManualSection(
                title = "情绪标签",
                content = """
                    · 💡 顿悟：突然想到的好点子
                    · 🔥 激动：令人兴奋的事情
                    · 😌 平静：宁静的时刻
                    · 🌙 怅然：有些感伤的时刻
                    · 🌿 温柔：温馨美好的瞬间
                """.trimIndent()
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

            // 标签系统
            ManualSection(
                title = "标签系统",
                content = """
                    1. 在记录页面点击「+ 添加标签」
                    2. 输入标签名称（如：工作、旅行、美食）
                    3. 点击确认添加
                    4. 可以为一条记录添加多个标签
                    5. 标签支持搜索和筛选
                """.trimIndent()
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

            // 时间轴
            ManualSection(
                title = "查看时间轴",
                content = """
                    1. 点击底部导航栏的「时光」
                    2. 所有记忆按时间分组展示
                    3. 支持按日期、月份、年份浏览
                    4. 点击任意记忆查看详情
                """.trimIndent()
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

            // 搜索
            ManualSection(
                title = "搜索记忆",
                content = """
                    1. 点击时间轴页面的搜索图标
                    2. 输入关键词（支持文字、地点、人物）
                    3. 搜索结果实时显示
                    4. 点击结果查看详情
                """.trimIndent()
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

            // 分享
            ManualSection(
                title = "分享记忆",
                content = """
                    1. 打开一条记忆的详情页
                    2. 点击右上角的分享按钮
                    3. 选择卡片模板（极简/拍立得/卡纸）
                    4. 预览效果后选择分享方式
                    5. 支持保存到相册或直接分享
                """.trimIndent()
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

            // 那年今日
            ManualSection(
                title = "那年今日",
                content = """
                    1. 点击底部导航栏的「我的」
                    2. 选择「那年今日」
                    3. 查看历史上的今天发生的事情
                    4. 重温过去的回忆
                """.trimIndent()
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

            // 数据导出
            ManualSection(
                title = "数据导出",
                content = """
                    1. 点击「我的」→「数据导出」
                    2. 选择导出格式（Markdown 或 PDF）
                    3. 等待导出完成
                    4. 选择保存位置或直接分享
                """.trimIndent()
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

            // 桌面小组件
            ManualSection(
                title = "桌面小组件",
                content = """
                    1. 长按桌面空白处
                    2. 选择「小组件」
                    3. 找到「拾忆」小组件
                    4. 拖动到桌面合适位置
                    5. 点击即可快速记录
                """.trimIndent()
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

            // 常见问题
            ManualSection(
                title = "常见问题",
                content = """
                    Q: 数据会丢失吗？
                    A: 数据存储在本地，只要不卸载 App 就不会丢失。建议定期导出备份。

                    Q: 如何开启通知提醒？
                    A: 前往「我的」→「通知与推送」，开启「那年今日提醒」。

                    Q: 地图功能如何使用？
                    A: 记录时自动获取位置信息，然后在「足迹」页面查看地图。

                    Q: 如何删除记忆？
                    A: 打开记忆详情页，点击删除按钮即可。
                """.trimIndent()
            )

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun ManualSection(title: String, content: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Text(
            text = content,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            lineHeight = MaterialTheme.typography.bodyMedium.lineHeight
        )
    }
}