package com.miaoxin.island.data

import java.text.DecimalFormat

/** 金额 / 时间格式化 */
object Fmt {

    private val money = DecimalFormat("#,##0.00")
    private val smallMoney = DecimalFormat("0.00")
    private val tinyMoney = DecimalFormat("0.0000")

    fun money(v: Double): String = if (v >= 1000) money.format(v) else smallMoney.format(v)

    /** 每秒收入保留 4 位，让跳动更明显 */
    fun perSecond(v: Double): String = tinyMoney.format(v)

    /** 秒 -> HH:MM:SS */
    fun clock(seconds: Double): String {
        val s = seconds.toLong().coerceAtLeast(0L)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return String.format("%02d:%02d:%02d", h, m, sec)
    }

    /** 分钟数 -> HH:mm */
    fun hhmm(minutesOfDay: Int): String {
        val m = minutesOfDay.coerceIn(0, 24 * 60)
        return String.format("%02d:%02d", m / 60, m % 60)
    }

    fun compact(v: Double): String = when {
        v >= 10000 -> String.format("%.1f万", v / 10000)
        v >= 1000 -> String.format("%.0f", v)
        v >= 10 -> smallMoney.format(v)
        else -> String.format("%.2f", v)
    }
}
