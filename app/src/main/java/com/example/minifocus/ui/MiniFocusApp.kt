package com.example.minifocus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.minifocus.data.GtdRepository
import com.example.minifocus.model.AppStateData
import com.example.minifocus.model.GtdProject
import com.example.minifocus.model.GtdTask
import com.example.minifocus.model.ProjectType
import java.time.LocalDate
import java.time.format.DateTimeFormatter

enum class PerspectiveTab(val title: String) {
    INBOX("收件箱"),
    PROJECTS("项目"),
    TAGS("标签"),
    FORECAST("预测"),
    FLAGGED("已旗标")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MiniFocusApp() {
    val context = LocalContext.current
    val repository = remember { GtdRepository(context) }
    var appState by remember { mutableStateOf(repository.loadState()) }

    fun updateState(newState: AppStateData) {
        appState = newState
        repository.saveState(newState)
    }

    var currentTab by remember { mutableStateOf(PerspectiveTab.INBOX) }
    var showAvailableOnly by remember { mutableStateOf(true) } // OmniFocus 核心过滤：仅看当前“可用”还是“剩余全部”
    var showCompleted by remember { mutableStateOf(false) }

    var editingTask by remember { mutableStateOf<GtdTask?>(null) }
    var isCreatingNewTask by remember { mutableStateOf(false) }
    var defaultProjectIdForNew by remember { mutableStateOf<String?>(null) }
    var showNewProjectDialog by remember { mutableStateOf(false) }
    var showQuickInboxDialog by remember { mutableStateOf(false) }

    val today = remember { LocalDate.now() }

    // 计算当前可用任务集合（处理“推迟日期”以及“顺序项目”规则）
    val availableTaskIds = remember(appState, today) {
        val activeTasks = appState.tasks.filter { !it.isCompleted }
        val sequentialFirstIds = mutableSetOf<String>()

        appState.projects.filter { it.type == ProjectType.SEQUENTIAL }.forEach { proj ->
            val firstTask = activeTasks
                .filter { it.projectId == proj.id }
                .sortedBy { it.orderIndex }
                .firstOrNull()
            if (firstTask != null) {
                sequentialFirstIds.add(firstTask.id)
            }
        }

        val sequentialProjectIds = appState.projects
            .filter { it.type == ProjectType.SEQUENTIAL }
            .map { it.id }
            .toSet()

        activeTasks.filter { task ->
            val notDeferred = !task.isDeferred(today)
            val isSeqOk = if (task.projectId != null && task.projectId in sequentialProjectIds) {
                task.id in sequentialFirstIds
            } else {
                true
            }
            notDeferred && isSeqOk
        }.map { it.id }.toSet()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = currentTab.title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                        Text(
                            text = if (showAvailableOnly) "视图：仅显示当前可用" else "视图：显示全部剩余",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    // 快速收件箱按钮（任何页面随时捕捉灵感）
                    IconButton(onClick = { showQuickInboxDialog = true }) {
                        Icon(
                            imageVector = Icons.Outlined.MoveToInbox,
                            contentDescription = "快速收入收件箱",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    // 视图过滤菜单（模仿 OmniFocus 眼睛视图选项）
                    var menuExpanded by remember { mutableStateOf(false) }
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Outlined.Visibility,
                            contentDescription = "视图选项"
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (showAvailableOnly) "✓ 仅显示可用动作" else "   仅显示可用动作") },
                            onClick = {
                                showAvailableOnly = true
                                menuExpanded = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (!showAvailableOnly) "✓ 显示所有剩余动作" else "   显示所有剩余动作") },
                            onClick = {
                                showAvailableOnly = false
                                menuExpanded = false
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(if (showCompleted) "✓ 显示已完成事项" else "   显示已完成事项") },
                            onClick = {
                                showCompleted = !showCompleted
                                menuExpanded = false
                            }
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                val inboxCount = appState.tasks.count { !it.isCompleted && it.projectId == null }
                val forecastCount = appState.tasks.count { !it.isCompleted && it.isDueTodayOrOverdue(today) }
                val flaggedCount = appState.tasks.count { !it.isCompleted && it.isFlagged }

                PerspectiveTab.entries.forEach { tab ->
                    val badgeCount = when (tab) {
                        PerspectiveTab.INBOX -> inboxCount
                        PerspectiveTab.FORECAST -> forecastCount
                        PerspectiveTab.FLAGGED -> flaggedCount
                        else -> 0
                    }
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (badgeCount > 0) {
                                        Badge { Text(badgeCount.toString()) }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = when (tab) {
                                        PerspectiveTab.INBOX -> Icons.Filled.Inbox
                                        PerspectiveTab.PROJECTS -> Icons.Filled.AccountTree
                                        PerspectiveTab.TAGS -> Icons.Filled.LocalOffer
                                        PerspectiveTab.FORECAST -> Icons.Filled.CalendarMonth
                                        PerspectiveTab.FLAGGED -> Icons.Filled.Flag
                                    },
                                    contentDescription = tab.title
                                )
                            }
                        },
                        label = { Text(tab.title, fontSize = 11.sp) }
                    )
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    defaultProjectIdForNew = null
                    editingTask = GtdTask(
                        title = "",
                        isFlagged = currentTab == PerspectiveTab.FLAGGED,
                        dueDate = if (currentTab == PerspectiveTab.FORECAST) today.toString() else null,
                        orderIndex = (appState.tasks.maxOfOrNull { it.orderIndex } ?: 0) + 1
                    )
                    isCreatingNewTask = true
                },
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Filled.Add, contentDescription = "新建事项", tint = Color.White)
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
        ) {
            fun filterTasks(raw: List<GtdTask>): List<GtdTask> {
                return raw.filter { task ->
                    val statusMatch = if (showCompleted) true else !task.isCompleted
                    val availMatch = if (!showAvailableOnly || task.isCompleted) true else (task.id in availableTaskIds)
                    statusMatch && availMatch
                }.sortedWith(compareBy({ it.isCompleted }, { it.orderIndex }))
            }

            when (currentTab) {
                PerspectiveTab.INBOX -> {
                    val inboxTasks = filterTasks(appState.tasks.filter { it.projectId == null })
                    TaskListContent(
                        tasks = inboxTasks,
                        projects = appState.projects,
                        availableIds = availableTaskIds,
                        emptyTip = "收件箱已清空！随时点击右上角收件箱图标捕捉新想法。",
                        onToggleComplete = { task ->
                            val updated = appState.tasks.map {
                                if (it.id == task.id) it.copy(isCompleted = !it.isCompleted) else it
                            }
                            updateState(appState.copy(tasks = updated))
                        },
                        onToggleFlag = { task ->
                            val updated = appState.tasks.map {
                                if (it.id == task.id) it.copy(isFlagged = !it.isFlagged) else it
                            }
                            updateState(appState.copy(tasks = updated))
                        },
                        onEditTask = {
                            isCreatingNewTask = false
                            editingTask = it
                        },
                        onDeleteTask = { task ->
                            updateState(appState.copy(tasks = appState.tasks.filter { it.id != task.id }))
                        }
                    )
                }

                PerspectiveTab.PROJECTS -> {
                    ProjectsPerspective(
                        projects = appState.projects,
                        tasks = appState.tasks,
                        availableIds = availableTaskIds,
                        showAvailableOnly = showAvailableOnly,
                        showCompleted = showCompleted,
                        onAddProject = { showNewProjectDialog = true },
                        onToggleProjectType = { proj ->
                            val nextType = if (proj.type == ProjectType.PARALLEL) ProjectType.SEQUENTIAL else ProjectType.PARALLEL
                            val updated = appState.projects.map {
                                if (it.id == proj.id) it.copy(type = nextType) else it
                            }
                            updateState(appState.copy(projects = updated))
                        },
                        onDeleteProject = { proj ->
                            // 删除项目时，将其下未完成任务退回收件箱
                            val updatedTasks = appState.tasks.map {
                                if (it.projectId == proj.id) it.copy(projectId = null) else it
                            }
                            updateState(
                                appState.copy(
                                    projects = appState.projects.filter { it.id != proj.id },
                                    tasks = updatedTasks
                                )
                            )
                        },
                        onAddTaskToProject = { projId ->
                            isCreatingNewTask = true
                            editingTask = GtdTask(
                                title = "",
                                projectId = projId,
                                orderIndex = (appState.tasks.maxOfOrNull { it.orderIndex } ?: 0) + 1
                            )
                        },
                        onToggleComplete = { task ->
                            val updated = appState.tasks.map {
                                if (it.id == task.id) it.copy(isCompleted = !it.isCompleted) else it
                            }
                            updateState(appState.copy(tasks = updated))
                        },
                        onToggleFlag = { task ->
                            val updated = appState.tasks.map {
                                if (it.id == task.id) it.copy(isFlagged = !it.isFlagged) else it
                            }
                            updateState(appState.copy(tasks = updated))
                        },
                        onEditTask = {
                            isCreatingNewTask = false
                            editingTask = it
                        },
                        onDeleteTask = { task ->
                            updateState(appState.copy(tasks = appState.tasks.filter { it.id != task.id }))
                        }
                    )
                }

                PerspectiveTab.TAGS -> {
                    TagsPerspective(
                        allTags = appState.customTags,
                        tasks = filterTasks(appState.tasks),
                        projects = appState.projects,
                        availableIds = availableTaskIds,
                        onAddTag = { newTag ->
                            val formatted = if (newTag.startsWith("@")) newTag else "@$newTag"
                            if (formatted !in appState.customTags) {
                                updateState(appState.copy(customTags = appState.customTags + formatted))
                            }
                        },
                        onToggleComplete = { task ->
                            val updated = appState.tasks.map {
                                if (it.id == task.id) it.copy(isCompleted = !it.isCompleted) else it
                            }
                            updateState(appState.copy(tasks = updated))
                        },
                        onToggleFlag = { task ->
                            val updated = appState.tasks.map {
                                if (it.id == task.id) it.copy(isFlagged = !it.isFlagged) else it
                            }
                            updateState(appState.copy(tasks = updated))
                        },
                        onEditTask = {
                            isCreatingNewTask = false
                            editingTask = it
                        },
                        onDeleteTask = { task ->
                            updateState(appState.copy(tasks = appState.tasks.filter { it.id != task.id }))
                        }
                    )
                }

                PerspectiveTab.FORECAST -> {
                    ForecastPerspective(
                        tasks = filterTasks(appState.tasks.filter { !it.dueDate.isNullOrBlank() || it.isDeferred(today) }),
                        projects = appState.projects,
                        availableIds = availableTaskIds,
                        today = today,
                        onToggleComplete = { task ->
                            val updated = appState.tasks.map {
                                if (it.id == task.id) it.copy(isCompleted = !it.isCompleted) else it
                            }
                            updateState(appState.copy(tasks = updated))
                        },
                        onToggleFlag = { task ->
                            val updated = appState.tasks.map {
                                if (it.id == task.id) it.copy(isFlagged = !it.isFlagged) else it
                            }
                            updateState(appState.copy(tasks = updated))
                        },
                        onEditTask = {
                            isCreatingNewTask = false
                            editingTask = it
                        },
                        onDeleteTask = { task ->
                            updateState(appState.copy(tasks = appState.tasks.filter { it.id != task.id }))
                        }
                    )
                }

                PerspectiveTab.FLAGGED -> {
                    val flaggedTasks = filterTasks(appState.tasks.filter { it.isFlagged })
                    TaskListContent(
                        tasks = flaggedTasks,
                        projects = appState.projects,
                        availableIds = availableTaskIds,
                        emptyTip = "暂无已旗标的重要事项。点击任务右侧旗帜图标可加入重点关注。",
                        onToggleComplete = { task ->
                            val updated = appState.tasks.map {
                                if (it.id == task.id) it.copy(isCompleted = !it.isCompleted) else it
                            }
                            updateState(appState.copy(tasks = updated))
                        },
                        onToggleFlag = { task ->
                            val updated = appState.tasks.map {
                                if (it.id == task.id) it.copy(isFlagged = !it.isFlagged) else it
                            }
                            updateState(appState.copy(tasks = updated))
                        },
                        onEditTask = {
                            isCreatingNewTask = false
                            editingTask = it
                        },
                        onDeleteTask = { task ->
                            updateState(appState.copy(tasks = appState.tasks.filter { it.id != task.id }))
                        }
                    )
                }
            }
        }
    }

    // 快速收入收件箱弹窗
    if (showQuickInboxDialog) {
        var quickTitle by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showQuickInboxDialog = false },
            title = { Text("快速收集到收件箱") },
            text = {
                OutlinedTextField(
                    value = quickTitle,
                    onValueChange = { quickTitle = it },
                    placeholder = { Text("输入脑海中的想法或待办...") },
                    singleLine = false,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (quickTitle.isNotBlank()) {
                            val newTask = GtdTask(
                                title = quickTitle.trim(),
                                projectId = null,
                                orderIndex = (appState.tasks.maxOfOrNull { it.orderIndex } ?: 0) + 1
                            )
                            updateState(appState.copy(tasks = appState.tasks + newTask))
                        }
                        showQuickInboxDialog = false
                    }
                ) {
                    Text("存入收件箱")
                }
            },
            dismissButton = {
                TextButton(onClick = { showQuickInboxDialog = false }) {
                    Text("取消")
                }
            }
        )
    }

    // 新建项目弹窗
    if (showNewProjectDialog) {
        var projName by remember { mutableStateOf("") }
        var projType by remember { mutableStateOf(ProjectType.PARALLEL) }
        AlertDialog(
            onDismissRequest = { showNewProjectDialog = false },
            title = { Text("新建 GTD 项目") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = projName,
                        onValueChange = { projName = it },
                        label = { Text("项目名称") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("项目推进模式：", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ProjectType.entries.forEach { type ->
                            FilterChip(
                                selected = projType == type,
                                onClick = { projType = type },
                                label = { Text(type.label) }
                            )
                        }
                    }
                    Text(
                        text = if (projType == ProjectType.SEQUENTIAL)
                            "顺序项目：任务必须按先后顺序完成，仅第一步显示为“可用”。"
                        else
                            "并行项目：项目内所有未推迟任务均可同时推进。",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (projName.isNotBlank()) {
                            val newProj = GtdProject(name = projName.trim(), type = projType)
                            updateState(appState.copy(projects = appState.projects + newProj))
                        }
                        showNewProjectDialog = false
                    }
                ) {
                    Text("创建")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewProjectDialog = false }) {
                    Text("取消")
                }
            }
        )
    }

    // 任务详情编辑检查器（模仿 OmniFocus Inspector）
    if (editingTask != null) {
        TaskInspectorDialog(
            task = editingTask!!,
            isNew = isCreatingNewTask,
            projects = appState.projects,
            allTags = appState.customTags,
            onDismiss = { editingTask = null },
            onSave = { savedTask ->
                val updatedList = if (isCreatingNewTask) {
                    appState.tasks + savedTask
                } else {
                    appState.tasks.map { if (it.id == savedTask.id) savedTask else it }
                }
                updateState(appState.copy(tasks = updatedList))
                editingTask = null
            }
        )
    }
}

@Composable
fun TaskListContent(
    tasks: List<GtdTask>,
    projects: List<GtdProject>,
    availableIds: Set<String>,
    emptyTip: String,
    onToggleComplete: (GtdTask) -> Unit,
    onToggleFlag: (GtdTask) -> Unit,
    onEditTask: (GtdTask) -> Unit,
    onDeleteTask: (GtdTask) -> Unit
) {
    if (tasks.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = emptyTip,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 14.sp
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(tasks, key = { it.id }) { task ->
            val projectName = projects.find { it.id == task.projectId }?.name
            val isAvail = task.id in availableIds
            TaskCardItem(
                task = task,
                projectName = projectName,
                isAvailable = isAvail,
                onToggleComplete = { onToggleComplete(task) },
                onToggleFlag = { onToggleFlag(task) },
                onClick = { onEditTask(task) },
                onDelete = { onDeleteTask(task) }
            )
        }
    }
}

@Composable
fun TaskCardItem(
    task: GtdTask,
    projectName: String?,
    isAvailable: Boolean,
    onToggleComplete: () -> Unit,
    onToggleFlag: () -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val today = remember { LocalDate.now() }
    val isOverdue = !task.isCompleted && task.isOverdue(today)
    val isDueToday = !task.isCompleted && task.dueDate == today.toString()

    val circleColor = when {
        task.isCompleted -> Color.Gray
        isOverdue -> Color(0xFFD32F2F)
        task.isFlagged -> Color(0xFFFF8F00)
        isAvailable -> MaterialTheme.colorScheme.primary
        else -> Color(0xFFB0BEC5)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isAvailable || task.isCompleted) Color.White else Color(0xFFF2F3F7)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // OmniFocus 风格状态圆圈按钮
            IconButton(
                onClick = onToggleComplete,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = if (task.isCompleted) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = "完成状态",
                    tint = circleColor,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    fontSize = 15.sp,
                    fontWeight = if (isAvailable && !task.isCompleted) FontWeight.Medium else FontWeight.Normal,
                    color = when {
                        task.isCompleted -> Color.Gray
                        !isAvailable -> Color(0xFF78909C)
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                )

                if (task.note.isNotBlank()) {
                    Text(
                        text = task.note,
                        fontSize = 12.sp,
                        color = Color.Gray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // 元数据标签行：所属项目 / 推迟日期 / 截止日期 / 标签
                val hasMeta = projectName != null || !task.deferDate.isNullOrBlank() ||
                        !task.dueDate.isNullOrBlank() || task.tags.isNotEmpty()
                if (hasMeta) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (projectName != null) {
                            MetaBadge(text = "📁 $projectName", bg = Color(0xFFEDE7F6), fg = Color(0xFF4527A0))
                        }
                        if (!task.deferDate.isNullOrBlank()) {
                            MetaBadge(text = "推迟: ${task.deferDate}", bg = Color(0xFFECEFF1), fg = Color(0xFF546E7A))
                        }
                        if (!task.dueDate.isNullOrBlank()) {
                            val dueBg = when {
                                isOverdue -> Color(0xFFFFEBEE)
                                isDueToday -> Color(0xFFFFF8E1)
                                else -> Color(0xFFE0F2F1)
                            }
                            val dueFg = when {
                                isOverdue -> Color(0xFFC62828)
                                isDueToday -> Color(0xFFEF6C00)
                                else -> Color(0xFF00695C)
                            }
                            MetaBadge(text = "截止: ${task.dueDate}", bg = dueBg, fg = dueFg)
                        }
                        task.tags.forEach { tag ->
                            MetaBadge(text = tag, bg = Color(0xFFE3F2FD), fg = Color(0xFF1565C0))
                        }
                    }
                }
            }

            // 旗标按钮
            IconButton(
                onClick = onToggleFlag,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = if (task.isFlagged) Icons.Filled.Flag else Icons.Outlined.OutlinedFlag,
                    contentDescription = "旗标",
                    tint = if (task.isFlagged) Color(0xFFFF8F00) else Color.LightGray,
                    modifier = Modifier.size(20.dp)
                )
            }

            // 删除按钮
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "删除",
                    tint = Color.LightGray,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun MetaBadge(text: String, bg: Color, fg: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(text = text, fontSize = 11.sp, color = fg)
    }
}

@Composable
fun ProjectsPerspective(
    projects: List<GtdProject>,
    tasks: List<GtdTask>,
    availableIds: Set<String>,
    showAvailableOnly: Boolean,
    showCompleted: Boolean,
    onAddProject: () -> Unit,
    onToggleProjectType: (GtdProject) -> Unit,
    onDeleteProject: (GtdProject) -> Unit,
    onAddTaskToProject: (String) -> Unit,
    onToggleComplete: (GtdTask) -> Unit,
    onToggleFlag: (GtdTask) -> Unit,
    onEditTask: (GtdTask) -> Unit,
    onDeleteTask: (GtdTask) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedButton(
                onClick = onAddProject,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.CreateNewFolder, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("新建项目（支持并行 / 顺序模式）")
            }
        }

        items(projects, key = { it.id }) { proj ->
            val projTasks = tasks.filter { it.projectId == proj.id }
                .filter { task ->
                    val statusOk = if (showCompleted) true else !task.isCompleted
                    val availOk = if (!showAvailableOnly || task.isCompleted) true else (task.id in availableIds)
                    statusOk && availOk
                }
                .sortedWith(compareBy({ it.isCompleted }, { it.orderIndex }))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFEDE7F6).copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = proj.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "模式：${proj.type.label}（点击右侧图标切换）",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { onToggleProjectType(proj) }) {
                            Icon(
                                imageVector = if (proj.type == ProjectType.SEQUENTIAL) Icons.Filled.FormatListNumbered else Icons.Filled.List,
                                contentDescription = "切换顺序/并行",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { onAddTaskToProject(proj.id) }) {
                            Icon(
                                imageVector = Icons.Filled.AddCircleOutline,
                                contentDescription = "添加项目任务",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { onDeleteProject(proj) }) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = "删除项目",
                                tint = Color.Gray
                            )
                        }
                    }

                    if (projTasks.isEmpty()) {
                        Text(
                            text = "当前视图下无待办动作",
                            fontSize = 12.sp,
                            color = Color.Gray,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    } else {
                        Spacer(modifier = Modifier.height(6.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            projTasks.forEach { task ->
                                TaskCardItem(
                                    task = task,
                                    projectName = null,
                                    isAvailable = task.id in availableIds,
                                    onToggleComplete = { onToggleComplete(task) },
                                    onToggleFlag = { onToggleFlag(task) },
                                    onClick = { onEditTask(task) },
                                    onDelete = { onDeleteTask(task) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TagsPerspective(
    allTags: List<String>,
    tasks: List<GtdTask>,
    projects: List<GtdProject>,
    availableIds: Set<String>,
    onAddTag: (String) -> Unit,
    onToggleComplete: (GtdTask) -> Unit,
    onToggleFlag: (GtdTask) -> Unit,
    onEditTask: (GtdTask) -> Unit,
    onDeleteTask: (GtdTask) -> Unit
) {
    var selectedTag by remember { mutableStateOf<String?>(null) }
    var newTagInput by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = selectedTag == null,
                onClick = { selectedTag = null },
                label = { Text("全部带标签") }
            )
            allTags.forEach { tag ->
                val count = tasks.count { tag in it.tags }
                FilterChip(
                    selected = selectedTag == tag,
                    onClick = { selectedTag = if (selectedTag == tag) null else tag },
                    label = { Text("$tag ($count)") }
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = newTagInput,
                onValueChange = { newTagInput = it },
                placeholder = { Text("新增上下文标签，如 @公司") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = {
                if (newTagInput.isNotBlank()) {
                    onAddTag(newTagInput.trim())
                    newTagInput = ""
                }
            }) {
                Text("添加")
            }
        }

        val filtered = if (selectedTag == null) {
            tasks.filter { it.tags.isNotEmpty() }
        } else {
            tasks.filter { selectedTag!! in it.tags }
        }

        TaskListContent(
            tasks = filtered,
            projects = projects,
            availableIds = availableIds,
            emptyTip = "该标签下暂无符合当前过滤条件的事项。",
            onToggleComplete = onToggleComplete,
            onToggleFlag = onToggleFlag,
            onEditTask = onEditTask,
            onDeleteTask = onDeleteTask
        )
    }
}

@Composable
fun ForecastPerspective(
    tasks: List<GtdTask>,
    projects: List<GtdProject>,
    availableIds: Set<String>,
    today: LocalDate,
    onToggleComplete: (GtdTask) -> Unit,
    onToggleFlag: (GtdTask) -> Unit,
    onEditTask: (GtdTask) -> Unit,
    onDeleteTask: (GtdTask) -> Unit
) {
    val overdue = tasks.filter { !it.isCompleted && it.isOverdue(today) }
    val dueToday = tasks.filter { !it.isCompleted && it.dueDate == today.toString() }
    val upcoming = tasks.filter {
        !it.isCompleted && !it.dueDate.isNullOrBlank() && LocalDate.parse(it.dueDate).isAfter(today)
    }.sortedBy { it.dueDate }
    val deferred = tasks.filter { !it.isCompleted && it.isDeferred(today) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (overdue.isNotEmpty()) {
            item { Text("⚠️ 已逾期 (${overdue.size})", fontWeight = FontWeight.Bold, color = Color(0xFFD32F2F)) }
            items(overdue, key = { "ov_${it.id}" }) { task ->
                TaskCardItem(
                    task = task,
                    projectName = projects.find { it.id == task.projectId }?.name,
                    isAvailable = task.id in availableIds,
                    onToggleComplete = { onToggleComplete(task) },
                    onToggleFlag = { onToggleFlag(task) },
                    onClick = { onEditTask(task) },
                    onDelete = { onDeleteTask(task) }
                )
            }
        }

        item { Text("📅 今天到期 (${dueToday.size})", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
        if (dueToday.isEmpty()) {
            item { Text("今天没有到期的截止事项。", fontSize = 13.sp, color = Color.Gray) }
        } else {
            items(dueToday, key = { "td_${it.id}" }) { task ->
                TaskCardItem(
                    task = task,
                    projectName = projects.find { it.id == task.projectId }?.name,
                    isAvailable = task.id in availableIds,
                    onToggleComplete = { onToggleComplete(task) },
                    onToggleFlag = { onToggleFlag(task) },
                    onClick = { onEditTask(task) },
                    onDelete = { onDeleteTask(task) }
                )
            }
        }

        if (upcoming.isNotEmpty()) {
            item { Text("🗓️ 未来截止计划 (${upcoming.size})", fontWeight = FontWeight.Bold, color = Color(0xFF00695C)) }
            items(upcoming, key = { "up_${it.id}" }) { task ->
                TaskCardItem(
                    task = task,
                    projectName = projects.find { it.id == task.projectId }?.name,
                    isAvailable = task.id in availableIds,
                    onToggleComplete = { onToggleComplete(task) },
                    onToggleFlag = { onToggleFlag(task) },
                    onClick = { onEditTask(task) },
                    onDelete = { onDeleteTask(task) }
                )
            }
        }

        if (deferred.isNotEmpty()) {
            item { Text("⏳ 已推迟（尚未到开始时间） (${deferred.size})", fontWeight = FontWeight.Bold, color = Color.Gray) }
            items(deferred, key = { "df_${it.id}" }) { task ->
                TaskCardItem(
                    task = task,
                    projectName = projects.find { it.id == task.projectId }?.name,
                    isAvailable = false,
                    onToggleComplete = { onToggleComplete(task) },
                    onToggleFlag = { onToggleFlag(task) },
                    onClick = { onEditTask(task) },
                    onDelete = { onDeleteTask(task) }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskInspectorDialog(
    task: GtdTask,
    isNew: Boolean,
    projects: List<GtdProject>,
    allTags: List<String>,
    onDismiss: () -> Unit,
    onSave: (GtdTask) -> Unit
) {
    var title by remember { mutableStateOf(task.title) }
    var note by remember { mutableStateOf(task.note) }
    var selectedProjectId by remember { mutableStateOf(task.projectId) }
    var selectedTags by remember { mutableStateOf(task.tags.toSet()) }
    var deferDate by remember { mutableStateOf(task.deferDate ?: "") }
    var dueDate by remember { mutableStateOf(task.dueDate ?: "") }
    var isFlagged by remember { mutableStateOf(task.isFlagged) }

    val today = remember { LocalDate.now() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "新建动作" else "动作检查器 (Inspector)") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("任务标题 *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("备注说明") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                // 选择所属项目
                Text("所属项目（不选则留在收件箱）：", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedProjectId == null,
                        onClick = { selectedProjectId = null },
                        label = { Text("收件箱") }
                    )
                    projects.forEach { proj ->
                        FilterChip(
                            selected = selectedProjectId == proj.id,
                            onClick = { selectedProjectId = proj.id },
                            label = { Text(proj.name) }
                        )
                    }
                }

                // 选择标签
                Text("上下文标签：", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    allTags.forEach { tag ->
                        val isSel = tag in selectedTags
                        FilterChip(
                            selected = isSel,
                            onClick = {
                                selectedTags = if (isSel) selectedTags - tag else selectedTags + tag
                            },
                            label = { Text(tag) }
                        )
                    }
                }

                // 推迟日期快捷设置
                Text("推迟至 (Defer - 到期前隐藏)：", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AssistChip(onClick = { deferDate = "" }, label = { Text("无") })
                    AssistChip(onClick = { deferDate = today.plusDays(1).toString() }, label = { Text("明天") })
                    AssistChip(onClick = { deferDate = today.plusDays(7).toString() }, label = { Text("下周") })
                }
                if (deferDate.isNotBlank()) {
                    Text("当前推迟至：$deferDate", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                }

                // 截止日期快捷设置
                Text("截止日期 (Due)：", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AssistChip(onClick = { dueDate = "" }, label = { Text("无") })
                    AssistChip(onClick = { dueDate = today.toString() }, label = { Text("今天") })
                    AssistChip(onClick = { dueDate = today.plusDays(1).toString() }, label = { Text("明天") })
                    AssistChip(onClick = { dueDate = today.plusDays(7).toString() }, label = { Text("+7天") })
                }
                if (dueDate.isNotBlank()) {
                    Text("当前截止日：$dueDate", fontSize = 11.sp, color = Color(0xFFC62828))
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isFlagged, onCheckedChange = { isFlagged = it })
                    Text("标记重点旗标 (Flag)", fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(
                            task.copy(
                                title = title.trim(),
                                note = note.trim(),
                                projectId = selectedProjectId,
                                tags = selectedTags.toList(),
                                deferDate = deferDate.ifBlank { null },
                                dueDate = dueDate.ifBlank { null },
                                isFlagged = isFlagged
                            )
                        )
                    }
                }
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}
