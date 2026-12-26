package com.miaoxin.island.data

import android.content.Context
import android.content.SharedPreferences

/**
 * 本地配置存取。轻量键值已足够，避免引入额外依赖。
 */
class AppPrefs(context: Context) {

    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("sec_salary_island", Context.MODE_PRIVATE)

    fun loadConfig(): SalaryConfig = SalaryConfig(
        baseType = runCatching { BaseType.valueOf(sp.getString(K_BASE, BaseType.MONTH.name)!!) }
            .getOrDefault(BaseType.MONTH),
        amount = sp.getFloat(K_AMOUNT, 12000f).toDouble(),
        workDaysPerMonth = sp.getFloat(K_DAYS, 21.75f).toDouble(),
        workHoursPerDay = sp.getFloat(K_HOURS, 8f).toDouble(),
        workStartMin = sp.getInt(K_START, 9 * 60),
        workEndMin = sp.getInt(K_END, 18 * 60),
        lunchEnabled = sp.getBoolean(K_LUNCH_ON, true),
        lunchStartMin = sp.getInt(K_LUNCH_START, 12 * 60),
        lunchEndMin = sp.getInt(K_LUNCH_END, 13 * 60)
    )

    fun saveConfig(c: SalaryConfig) {
        sp.edit()
            .putString(K_BASE, c.baseType.name)
            .putFloat(K_AMOUNT, c.amount.toFloat())
            .putFloat(K_DAYS, c.workDaysPerMonth.toFloat())
            .putFloat(K_HOURS, c.workHoursPerDay.toFloat())
            .putInt(K_START, c.workStartMin)
            .putInt(K_END, c.workEndMin)
            .putBoolean(K_LUNCH_ON, c.lunchEnabled)
            .putInt(K_LUNCH_START, c.lunchStartMin)
            .putInt(K_LUNCH_END, c.lunchEndMin)
            .apply()
    }

    /** 灵动岛是否启用（用于开机自启判断） */
    var islandEnabled: Boolean
        get() = sp.getBoolean(K_ENABLED, false)
        set(value) = sp.edit().putBoolean(K_ENABLED, value).apply()

    /** 岛距屏幕顶部的距离（dp），-1 表示尚未记录、由系统自动计算 */
    var topOffsetDp: Int
        get() = sp.getInt(K_TOP, -1)
        set(value) = sp.edit().putInt(K_TOP, value).apply()

    /** 缩放 0.8 ~ 1.4 */
    var scale: Float
        get() = sp.getFloat(K_SCALE, 1f)
        set(value) = sp.edit().putFloat(K_SCALE, value.coerceIn(0.75f, 1.5f)).apply()

    /** 低功耗模式：刷新从 50ms 降到 500ms */
    var lowPower: Boolean
        get() = sp.getBoolean(K_LOW_POWER, false)
        set(value) = sp.edit().putBoolean(K_LOW_POWER, value).apply()

    /** 是否已看过小米自启动引导 */
    var bootGuideShown: Boolean
        get() = sp.getBoolean(K_BOOT_GUIDE, false)
        set(value) = sp.edit().putBoolean(K_BOOT_GUIDE, value).apply()

    companion object {
        private const val K_BASE = "base_type"
        private const val K_AMOUNT = "amount"
        private const val K_DAYS = "work_days"
        private const val K_HOURS = "work_hours"
        private const val K_START = "work_start"
        private const val K_END = "work_end"
        private const val K_LUNCH_ON = "lunch_on"
        private const val K_LUNCH_START = "lunch_start"
        private const val K_LUNCH_END = "lunch_end"
        private const val K_ENABLED = "island_enabled"
        private const val K_TOP = "island_top_dp"
        private const val K_SCALE = "island_scale"
        private const val K_LOW_POWER = "low_power"
        private const val K_BOOT_GUIDE = "boot_guide_shown"

        @Volatile
        private var instance: AppPrefs? = null

        fun get(context: Context): AppPrefs =
            instance ?: synchronized(this) {
                instance ?: AppPrefs(context).also { instance = it }
            }
    }
}
