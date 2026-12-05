package com.example.minifocus.model

import java.time.LocalDate
import java.util.UUID

enum class ProjectType(val label: String) {
    PARALLEL("并行项目"),
    SEQUENTIAL("顺序项目")
}

data class GtdProject(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val type: ProjectType = ProjectType.PARALLEL,
    val createdAt: Long = System.currentTimeMillis()
)

data class GtdTask(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val note: String = "",
    val projectId: String? = null, // null 代表在“收件箱”中
    val tags: List<String> = emptyList(),
    val deferDate: String? = null, // ISO 格式 yyyy-MM-dd，推迟开始日期
    val dueDate: String? = null,   // ISO 格式 yyyy-MM-dd，截止日期
    val isFlagged: Boolean = false,
    val isCompleted: Boolean = false,
    val orderIndex: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun isDeferred(today: LocalDate = LocalDate.now()): Boolean {
        if (deferDate.isNullOrBlank()) return false
        return try {
            LocalDate.parse(deferDate).isAfter(today)
        } catch (e: Exception) {
            false
        }
    }

    fun isDueTodayOrOverdue(today: LocalDate = LocalDate.now()): Boolean {
        if (dueDate.isNullOrBlank()) return false
        return try {
            !LocalDate.parse(dueDate).isAfter(today)
        } catch (e: Exception) {
            false
        }
    }

    fun isOverdue(today: LocalDate = LocalDate.now()): Boolean {
        if (dueDate.isNullOrBlank()) return false
        return try {
            LocalDate.parse(dueDate).isBefore(today)
        } catch (e: Exception) {
            false
        }
    }
}

data class AppStateData(
    val projects: List<GtdProject> = emptyList(),
    val tasks: List<GtdTask> = emptyList(),
    val customTags: List<String> = listOf("@电脑", "@手机", "@外出", "@电话", "@低精力", "@等待回复")
)
