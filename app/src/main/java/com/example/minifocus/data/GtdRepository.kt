package com.example.minifocus.data

import android.content.Context
import com.example.minifocus.model.AppStateData
import com.example.minifocus.model.GtdProject
import com.example.minifocus.model.GtdTask
import com.example.minifocus.model.ProjectType
import com.google.gson.Gson
import java.time.LocalDate

class GtdRepository(context: Context) {
    private val prefs = context.getSharedPreferences("minifocus_gtd_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val storageKey = "gtd_app_state_v1"

    fun loadState(): AppStateData {
        val json = prefs.getString(storageKey, null)
        if (json.isNullOrBlank()) {
            val initial = createSampleData()
            saveState(initial)
            return initial
        }
        return try {
            gson.fromJson(json, AppStateData::class.java) ?: createSampleData()
        } catch (e: Exception) {
            createSampleData()
        }
    }

    fun saveState(state: AppStateData) {
        prefs.edit().putString(storageKey, gson.toJson(state)).apply()
    }

    private fun createSampleData(): AppStateData {
        val today = LocalDate.now()
        val p1 = GtdProject(name = "个人日常与生活", type = ProjectType.PARALLEL)
        val p2 = GtdProject(name = "新产品发布准备（顺序）", type = ProjectType.SEQUENTIAL)

        val sampleTasks = listOf(
            GtdTask(
                title = "欢迎使用 MiniFocus！点击右上角或右下角快速收集事项",
                note = "收件箱用来暂存未分类的想法，稍后再分配项目和标签。",
                projectId = null,
                tags = listOf("@手机"),
                isFlagged = true,
                orderIndex = 0
            ),
            GtdTask(
                title = "预约周末牙科检查",
                projectId = p1.id,
                tags = listOf("@电话"),
                dueDate = today.toString(),
                orderIndex = 1
            ),
            GtdTask(
                title = "第一步：整理需求文档与核心功能列表",
                projectId = p2.id,
                tags = listOf("@电脑"),
                dueDate = today.plusDays(1).toString(),
                orderIndex = 2
            ),
            GtdTask(
                title = "第二步：评审 UI 原型（顺序项目中前一步完成后才变为可用）",
                projectId = p2.id,
                tags = listOf("@电脑"),
                orderIndex = 3
            ),
            GtdTask(
                title = "下个月准备体检预约（已推迟，暂不干扰当前视图）",
                projectId = p1.id,
                tags = listOf("@外出"),
                deferDate = today.plusDays(14).toString(),
                orderIndex = 4
            )
        )

        return AppStateData(
            projects = listOf(p1, p2),
            tasks = sampleTasks
        )
    }
}
