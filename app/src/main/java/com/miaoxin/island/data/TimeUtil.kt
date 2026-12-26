package com.miaoxin.island.data

import java.time.LocalTime

/** 当前时刻在一天中的秒数（含毫秒小数） */
fun nowSecondOfDay(): Double {
    val t = LocalTime.now()
    return t.toSecondOfDay() + t.nano / 1_000_000_000.0
}
