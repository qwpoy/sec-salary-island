package com.miaoxin.island.data

import kotlin.math.max
import kotlin.math.min

/** 计薪基准 */
enum class BaseType(val label: String) {
    MONTH("月薪"),
    YEAR("年薪"),
    HOUR("时薪")
}

/**
 * 薪资与工时配置。
 * 时间字段统一使用「当天 0 点起的分钟数」，例如 09:00 = 540。
 */
data class SalaryConfig(
    val baseType: BaseType = BaseType.MONTH,
    val amount: Double = 12000.0,
    val workDaysPerMonth: Double = 21.75,
    val workHoursPerDay: Double = 8.0,
    val workStartMin: Int = 9 * 60,
    val workEndMin: Int = 18 * 60,
    val lunchEnabled: Boolean = true,
    val lunchStartMin: Int = 12 * 60,
    val lunchEndMin: Int = 13 * 60
) {
    private val safeDays: Double get() = workDaysPerMonth.coerceAtLeast(0.1)
    private val safeHours: Double get() = workHoursPerDay.coerceAtLeast(0.1)

    /** 折算出的月薪 */
    val monthly: Double
        get() = when (baseType) {
            BaseType.MONTH -> amount
            BaseType.YEAR -> amount / 12.0
            BaseType.HOUR -> amount * safeHours * safeDays
        }

    /** 折算出的日薪（按配置的日工时） */
    val daily: Double
        get() = when (baseType) {
            BaseType.HOUR -> amount * safeHours
            else -> monthly / safeDays
        }

    /** 时薪 */
    val hourly: Double
        get() = when (baseType) {
            BaseType.HOUR -> amount
            else -> daily / safeHours
        }

    /** 每秒收入，核心数字 */
    val perSecond: Double get() = hourly / 3600.0

    val perMinute: Double get() = perSecond * 60.0

    /** 当天在岗秒数（已扣除午休） */
    val totalWorkSeconds: Double
        get() {
            val span = (workEndMin - workStartMin) * 60.0
            if (span <= 0.0) return 0.0
            return (span - lunchSecondsInRange()).coerceAtLeast(0.0)
        }

    /** 一天的目标收入 */
    val dailyGoal: Double get() = perSecond * totalWorkSeconds

    private fun lunchSecondsInRange(): Double {
        if (!lunchEnabled) return 0.0
        val a1 = (workStartMin * 60).toDouble()
        val a2 = (workEndMin * 60).toDouble()
        val b1 = (lunchStartMin * 60).toDouble()
        val b2 = (lunchEndMin * 60).toDouble()
        return max(0.0, min(a2, b2) - max(a1, b1))
    }

    /**
     * 截至 [nowSecondOfDay] 已经产生的在岗秒数（自动裁剪到上下班区间，并扣除午休）。
     * 上班前为 0，下班后等于全天在岗时长。
     */
    fun elapsedWorkSeconds(nowSecondOfDay: Double): Double {
        val span = (workEndMin - workStartMin) * 60.0
        if (span <= 0.0) return 0.0
        val startSec = (workStartMin * 60).toDouble()
        val endSec = (workEndMin * 60).toDouble()
        val cursor = nowSecondOfDay.coerceIn(startSec, endSec)
        val raw = cursor - startSec
        if (!lunchEnabled) return raw
        val b1 = (lunchStartMin * 60).toDouble()
        val b2 = (lunchEndMin * 60).toDouble()
        val lunchPassed = max(0.0, min(cursor, b2) - max(startSec, b1))
        return (raw - lunchPassed).coerceAtLeast(0.0)
    }

    /** 今日进度 0..1 */
    fun progress(nowSecondOfDay: Double): Float {
        val total = totalWorkSeconds
        if (total <= 0.0) return 0f
        return (elapsedWorkSeconds(nowSecondOfDay) / total).toFloat().coerceIn(0f, 1f)
    }

    /** 距离下班还有多少秒，已下班返回 0 */
    fun secondsToOffWork(nowSecondOfDay: Double): Double {
        val total = totalWorkSeconds
        return (total - elapsedWorkSeconds(nowSecondOfDay)).coerceAtLeast(0.0)
    }

    fun isOffWork(nowSecondOfDay: Double): Boolean = secondsToOffWork(nowSecondOfDay) <= 0.0

    fun isBeforeWork(nowSecondOfDay: Double): Boolean = nowSecondOfDay < workStartMin * 60
}
