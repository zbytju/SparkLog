package com.sparklog.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.sparklog.app.data.model.EntryBarrier
import com.sparklog.app.data.model.ExplorationStatus

@Database(
    entities = [
        SparkItemEntity::class,
        MilestoneEntity::class,
        ActionLogEntity::class,
        AiAnalysisEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class SparkDatabase : RoomDatabase() {
    abstract fun sparkDao(): SparkDao

    companion object {
        @Volatile
        private var INSTANCE: SparkDatabase? = null

        fun getInstance(context: Context): SparkDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SparkDatabase::class.java,
                    "sparklog.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

object SampleDataSeeder {
    suspend fun seedIfNeeded(dao: SparkDao, nowMillis: Long = System.currentTimeMillis()) {
        if (dao.countItems() > 0) return

        val dayMs = 24L * 60L * 60L * 1000L

        val coffeeId = "sample-pour-over-coffee"
        val rustId = "sample-rust-basics"
        val filmId = "sample-street-photography"

        val items = listOf(
            SparkItemEntity(
                id = coffeeId,
                title = "手冲精品咖啡入门",
                category = "生活体验",
                tags = "手冲,风味轮,日常仪式",
                status = ExplorationStatus.ACTIVE.name,
                motivation = "想在周末早晨自己冲出一杯酸甜平衡、不苦涩的浅烘耶加雪菲。",
                excitement = 5,
                barrier = EntryBarrier.LOW.name,
                referenceNotes = "三段式注水：92°C 水温，粉水比 1:15，闷蒸 30 秒。",
                masteryPercent = 48,
                manualMasteryOverride = false,
                isSample = true,
                createdAt = nowMillis - 12 * dayMs,
                updatedAt = nowMillis - 1 * dayMs,
                startedAt = nowMillis - 10 * dayMs
            ),
            SparkItemEntity(
                id = rustId,
                title = "Rust 所有权与命令行小工具",
                category = "技术探索",
                tags = "Rust,系统编程,CLI",
                status = ExplorationStatus.ACTIVE.name,
                motivation = "一直对零成本抽象和内存安全很好奇，想写一个自己的本地文件整理 CLI。",
                excitement = 4,
                barrier = EntryBarrier.HIGH.name,
                referenceNotes = "官方《The Rust Programming Language》第 1–12 章 + rustlings 练习。",
                masteryPercent = 28,
                manualMasteryOverride = false,
                isSample = true,
                createdAt = nowMillis - 18 * dayMs,
                updatedAt = nowMillis - 8 * dayMs,
                startedAt = nowMillis - 15 * dayMs
            ),
            SparkItemEntity(
                id = filmId,
                title = "胶片街拍与光影构图",
                category = "创意手作",
                tags = "摄影,光影,周末散步",
                status = ExplorationStatus.SPARK.name,
                motivation = "想放慢按快门的节奏，用有限张数去观察城市傍晚的线条和光线。",
                excitement = 4,
                barrier = EntryBarrier.MEDIUM.name,
                referenceNotes = "可以先从手机黑白定焦模式练起，再考虑入门胶片机。",
                masteryPercent = 5,
                manualMasteryOverride = false,
                isSample = true,
                createdAt = nowMillis - 5 * dayMs,
                updatedAt = nowMillis - 5 * dayMs
            )
        )

        val milestones = listOf(
            MilestoneEntity(
                id = "sample-ms-c1",
                sparkItemId = coffeeId,
                title = "备齐 V60 滤杯、手冲壶与电子秤",
                note = "无需一步到位，先用入门温控壶即可",
                isCompleted = true,
                sortOrder = 0,
                createdAt = nowMillis - 11 * dayMs,
                completedAt = nowMillis - 10 * dayMs
            ),
            MilestoneEntity(
                id = "sample-ms-c2",
                sparkItemId = coffeeId,
                title = "掌握 1:15 粉水比与三段式注水节奏",
                note = "控制总萃取时间在 2 分 10 秒左右",
                isCompleted = true,
                sortOrder = 1,
                createdAt = nowMillis - 10 * dayMs,
                completedAt = nowMillis - 4 * dayMs
            ),
            MilestoneEntity(
                id = "sample-ms-c3",
                sparkItemId = coffeeId,
                title = "对比不同研磨度对酸甜与苦涩的影响",
                note = "同一支豆子做粗/中/细三杯横向品测",
                isCompleted = false,
                sortOrder = 2,
                createdAt = nowMillis - 4 * dayMs
            ),
            MilestoneEntity(
                id = "sample-ms-c4",
                sparkItemId = coffeeId,
                title = "尝试水洗与日晒两种处理法风味辨识",
                isCompleted = false,
                sortOrder = 3,
                createdAt = nowMillis - 4 * dayMs
            ),
            MilestoneEntity(
                id = "sample-ms-r1",
                sparkItemId = rustId,
                title = "装好 rustup 与 Cargo，完成前 15 道 rustlings",
                isCompleted = true,
                sortOrder = 0,
                createdAt = nowMillis - 15 * dayMs,
                completedAt = nowMillis - 12 * dayMs
            ),
            MilestoneEntity(
                id = "sample-ms-r2",
                sparkItemId = rustId,
                title = "吃透借用检查器与常见生命周期标注",
                isCompleted = false,
                sortOrder = 1,
                createdAt = nowMillis - 12 * dayMs
            ),
            MilestoneEntity(
                id = "sample-ms-r3",
                sparkItemId = rustId,
                title = "用 clap 写出第一个可运行的目录统计 CLI",
                isCompleted = false,
                sortOrder = 2,
                createdAt = nowMillis - 12 * dayMs
            )
        )

        val logs = listOf(
            ActionLogEntity(
                id = "sample-log-c1",
                sparkItemId = coffeeId,
                content = "第一次用 15g 豆子配 225ml 水，总时长 2 分 20 秒，花香挺明显。",
                blocker = "尾段水流有点晃，略微带一点点涩感。",
                durationMinutes = 25,
                createdAt = nowMillis - 6 * dayMs
            ),
            ActionLogEntity(
                id = "sample-log-c2",
                sparkItemId = coffeeId,
                content = "调粗了一格研磨并把水温降到 90°C，涩味消失了，余韵干净很多。",
                blocker = "",
                durationMinutes = 20,
                createdAt = nowMillis - 1 * dayMs
            ),
            ActionLogEntity(
                id = "sample-log-r1",
                sparkItemId = rustId,
                content = "刷完了变量、函数、结构体和枚举练习，match 模式匹配很舒服。",
                blocker = "遇到可变借用与不可变借用共存时还是容易报编译错，需要多写几个小例子。",
                durationMinutes = 65,
                createdAt = nowMillis - 8 * dayMs
            )
        )

        items.forEach { dao.upsertItem(it) }
        dao.upsertMilestones(milestones)
        logs.forEach { dao.upsertActionLog(it) }
    }
}
