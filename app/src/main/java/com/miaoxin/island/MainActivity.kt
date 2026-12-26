package com.miaoxin.island

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.miaoxin.island.data.AppPrefs
import com.miaoxin.island.data.BaseType
import com.miaoxin.island.data.Fmt
import com.miaoxin.island.data.SalaryConfig
import com.miaoxin.island.data.nowSecondOfDay
import com.miaoxin.island.service.IslandService
import com.miaoxin.island.ui.Accent
import com.miaoxin.island.ui.Ink
import com.miaoxin.island.ui.IslandCard
import com.miaoxin.island.ui.MiaoXinTheme
import com.miaoxin.island.ui.Panel
import com.miaoxin.island.ui.PanelHi
import com.miaoxin.island.ui.TextDim
import com.miaoxin.island.ui.TextMain
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MiaoXinTheme {
                Box(Modifier.fillMaxSize().background(Ink)) {
                    SettingsScreen()
                }
            }
        }
    }
}

private enum class TimeSlot(val label: String) {
    WORK_START("上班"),
    WORK_END("下班"),
    LUNCH_START("午休开始"),
    LUNCH_END("午休结束")
}

@Composable
private fun SettingsScreen() {
    val context = LocalContext.current
    val prefs = remember { AppPrefs.get(context) }

    var cfg by remember { mutableStateOf(prefs.loadConfig()) }
    var enabled by remember { mutableStateOf(prefs.islandEnabled) }
    var scale by remember { mutableFloatStateOf(prefs.scale) }
    var topDp by remember { mutableIntStateOf(prefs.topOffsetDp.coerceAtLeast(0)) }
    var lowPower by remember { mutableStateOf(prefs.lowPower) }
    var overlayOk by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var notiOk by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    var editing by remember { mutableStateOf<TimeSlot?>(null) }
    var showBootGuide by remember { mutableStateOf(false) }

    fun persist(next: SalaryConfig) {
        cfg = next
        prefs.saveConfig(next)
        if (enabled) IslandService.refresh(context)
    }

    val notiPermission = androidx.activity.compose.rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> notiOk = granted }

    // 回到前台时刷新权限状态（用户可能刚在系统设置里开了权限）
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlayOk = Settings.canDrawOverlays(context)
                notiOk = NotificationManagerCompat.from(context).areNotificationsEnabled()
                enabled = prefs.islandEnabled
                if (prefs.topOffsetDp >= 0) topDp = prefs.topOffsetDp
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    fun requestOverlay() {
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}")
                )
            )
        }
    }

    fun toggleIsland(on: Boolean) {
        if (on) {
            if (!overlayOk) {
                requestOverlay()
                return
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notiOk) {
                notiPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
            enabled = true
            prefs.islandEnabled = true
            IslandService.start(context)
            if (!prefs.bootGuideShown) showBootGuide = true
        } else {
            enabled = false
            prefs.islandEnabled = false
            IslandService.stop(context)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
    ) {
        Spacer(Modifier.height(28.dp))

        // 标题
        Row(verticalAlignment = Alignment.Bottom) {
            Text("秒薪岛", color = TextMain, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(8.dp))
            Text("每秒都在进账", color = TextDim, fontSize = 12.sp, modifier = Modifier.padding(bottom = 4.dp))
        }
        Spacer(Modifier.height(16.dp))

        // 预览
        PreviewCard(cfg)
        Spacer(Modifier.height(16.dp))

        // 开关
        Section("灵动岛") {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (enabled) "已开启 · 岛常驻屏幕顶部" else "未开启",
                        color = TextMain,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "点岛展开详情，长按可拖动位置",
                        color = TextDim,
                        fontSize = 11.sp
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = { toggleIsland(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF00281D),
                        checkedTrackColor = Accent,
                        uncheckedTrackColor = PanelHi
                    )
                )
            }
            Spacer(Modifier.height(12.dp))
            PermissionRow("悬浮窗权限", overlayOk) { requestOverlay() }
            Spacer(Modifier.height(8.dp))
            PermissionRow("常驻通知", notiOk) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notiPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            PermissionRow("电池不受限制（防后台被杀）", isIgnoringBattery(context)) {
                runCatching {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            Uri.parse("package:${context.packageName}")
                        )
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // 薪资
        Section("薪资") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BaseType.entries.forEach { type ->
                    val selected = cfg.baseType == type
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) Accent.copy(alpha = 0.16f) else PanelHi)
                            .border(
                                1.dp,
                                if (selected) Accent.copy(alpha = 0.7f) else Color(0x14FFFFFF),
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { persist(cfg.copy(baseType = type)) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            type.label,
                            color = if (selected) Accent else TextDim,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            AmountField(cfg, ::persist)
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MiniStat("每秒", "¥" + Fmt.perSecond(cfg.perSecond))
                MiniStat("每分钟", "¥" + Fmt.money(cfg.perMinute))
                MiniStat("每小时", "¥" + Fmt.compact(cfg.hourly))
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MiniStat("每天", "¥" + Fmt.compact(cfg.daily))
                MiniStat("每月", "¥" + Fmt.compact(cfg.monthly))
                MiniStat("今日目标", "¥" + Fmt.compact(cfg.dailyGoal))
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "算法：月薪 ÷ 计薪天数 ÷ 日工时 ÷ 3600 = 每秒收入",
                color = TextDim,
                fontSize = 10.sp
            )
        }

        Spacer(Modifier.height(14.dp))

        // 工时
        Section("工时") {
            NumberRow(
                title = "每月计薪天数",
                value = cfg.workDaysPerMonth,
                range = 15f..26f,
                onChange = { persist(cfg.copy(workDaysPerMonth = it)) }
            )
            Spacer(Modifier.height(10.dp))
            NumberRow(
                title = "每天工时（小时）",
                value = cfg.workHoursPerDay,
                range = 4f..14f,
                onChange = { persist(cfg.copy(workHoursPerDay = it)) }
            )
            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TimeChip(TimeSlot.WORK_START, Fmt.hhmm(cfg.workStartMin), Modifier.weight(1f)) {
                    editing = TimeSlot.WORK_START
                }
                TimeChip(TimeSlot.WORK_END, Fmt.hhmm(cfg.workEndMin), Modifier.weight(1f)) {
                    editing = TimeSlot.WORK_END
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("午休不计薪", color = TextMain, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Switch(
                    checked = cfg.lunchEnabled,
                    onCheckedChange = { persist(cfg.copy(lunchEnabled = it)) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF00281D),
                        checkedTrackColor = Accent,
                        uncheckedTrackColor = PanelHi
                    )
                )
            }
            if (cfg.lunchEnabled) {
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TimeChip(TimeSlot.LUNCH_START, Fmt.hhmm(cfg.lunchStartMin), Modifier.weight(1f)) {
                        editing = TimeSlot.LUNCH_START
                    }
                    TimeChip(TimeSlot.LUNCH_END, Fmt.hhmm(cfg.lunchEndMin), Modifier.weight(1f)) {
                        editing = TimeSlot.LUNCH_END
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // 外观
        Section("岛的外观") {
            Text("缩放 " + String.format("%.2f", scale) + "×", color = TextDim, fontSize = 12.sp)
            Slider(
                value = scale,
                onValueChange = {
                    scale = it
                    prefs.scale = it
                    if (enabled) IslandService.refresh(context)
                },
                valueRange = 0.8f..1.4f,
                colors = SliderDefaults.colors(
                    thumbColor = Accent,
                    activeTrackColor = Accent,
                    inactiveTrackColor = PanelHi
                )
            )
            Text(
                "顶部位置 " + topDp + " dp，拖动岛本身也能改",
                color = TextDim,
                fontSize = 12.sp
            )
            Slider(
                value = topDp.toFloat(),
                onValueChange = {
                    topDp = it.toInt()
                    prefs.topOffsetDp = topDp
                    if (enabled) IslandService.refresh(context)
                },
                valueRange = 0f..160f,
                colors = SliderDefaults.colors(
                    thumbColor = Accent,
                    activeTrackColor = Accent,
                    inactiveTrackColor = PanelHi
                )
            )
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("省电模式", color = TextMain, fontSize = 13.sp)
                    Text("刷新降到 0.5 秒一次，2K 屏更耐用", color = TextDim, fontSize = 11.sp)
                }
                Switch(
                    checked = lowPower,
                    onCheckedChange = {
                        lowPower = it
                        prefs.lowPower = it
                        if (enabled) IslandService.refresh(context)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF00281D),
                        checkedTrackColor = Accent,
                        uncheckedTrackColor = PanelHi
                    )
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // 红米适配说明
        Section("红米 / 小米 适配") {
            Tip("1. 设置 → 应用设置 → 应用管理 → 秒薪岛 → 自启动：允许")
            Tip("2. 同一页「省电策略」选「无限制」，否则息屏后岛会被清掉")
            Tip("3. 最近任务里长按本应用加锁，防止一键清理")
            Tip("4. 若岛被顶部挖孔挡住，用上面「顶部位置」往下挪一点")
            Spacer(Modifier.height(6.dp))
            Text(
                text = "本机 " + Build.MANUFACTURER + " " + Build.MODEL + " · " +
                    LocalContext.current.resources.displayMetrics.widthPixels + "×" +
                    LocalContext.current.resources.displayMetrics.heightPixels,
                color = TextDim,
                fontSize = 10.sp
            )
        }

        Spacer(Modifier.height(20.dp))
        Text(
            "v1.0.0 · 数据只存在本机",
            color = Color(0xFF55555F),
            fontSize = 10.sp,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(30.dp))
    }

    // 时间选择弹窗
    editing?.let { slot ->
        val initial = when (slot) {
            TimeSlot.WORK_START -> cfg.workStartMin
            TimeSlot.WORK_END -> cfg.workEndMin
            TimeSlot.LUNCH_START -> cfg.lunchStartMin
            TimeSlot.LUNCH_END -> cfg.lunchEndMin
        }
        TimePickDialog(
            initialMinuteOfDay = initial,
            onDismiss = { editing = null },
            onConfirm = { m ->
                persist(
                    when (slot) {
                        TimeSlot.WORK_START -> cfg.copy(workStartMin = m)
                        TimeSlot.WORK_END -> cfg.copy(workEndMin = m)
                        TimeSlot.LUNCH_START -> cfg.copy(lunchStartMin = m)
                        TimeSlot.LUNCH_END -> cfg.copy(lunchEndMin = m)
                    }
                )
                editing = null
            }
        )
    }

    if (showBootGuide) {
        AlertDialog(
            onDismissRequest = { showBootGuide = false; prefs.bootGuideShown = true },
            title = { Text("还差一步") },
            text = {
                Text(
                    "小米 / 红米 会清理后台应用。\n请到「设置 → 应用管理 → 秒薪岛」里允许自启动，并把省电策略设为「无限制」，岛才能一直留在屏幕顶部。",
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { showBootGuide = false; prefs.bootGuideShown = true }) { Text("知道了") }
            }
        )
    }
}

// ---------------- 小组件 ----------------

@Composable
private fun PreviewCard(cfg: SalaryConfig) {
    var now by remember { mutableStateOf(nowSecondOfDay()) }
    var expanded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            now = nowSecondOfDay()
            delay(50)
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF15151C), Color(0xFF0A0A0F))))
            .border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(22.dp))
            .clickable { expanded = !expanded }
            .padding(vertical = 26.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            IslandCard(config = cfg, nowSecondOfDay = now, expanded = expanded)
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (expanded) "点一下收起" else "点一下展开预览",
                color = Color(0xFF4E4E58),
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Panel)
            .border(1.dp, Color(0x10FFFFFF), RoundedCornerShape(20.dp))
            .padding(16.dp)
    ) {
        Text(title, color = Accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun PermissionRow(label: String, granted: Boolean, onRequest: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (granted) Accent else Color(0xFFE0664C))
        )
        Spacer(Modifier.width(8.dp))
        Text(label, color = if (granted) TextDim else TextMain, fontSize = 12.sp, modifier = Modifier.weight(1f))
        if (!granted) {
            Text(
                "去开启",
                color = Accent,
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Accent.copy(alpha = 0.12f))
                    .clickable { onRequest() }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        } else {
            Text("已开启", color = Accent.copy(alpha = 0.75f), fontSize = 11.sp)
        }
    }
}

@Composable
private fun AmountField(cfg: SalaryConfig, onChange: (SalaryConfig) -> Unit) {
    var text by remember { mutableStateOf(trimNumber(cfg.amount)) }
    OutlinedTextField(
        value = text,
        onValueChange = { s ->
            if (s.length <= 9 && s.all { it.isDigit() || it == '.' } && s.count { it == '.' } <= 1) {
                text = s
                s.toDoubleOrNull()?.let { onChange(cfg.copy(amount = it)) }
            }
        },
        label = { Text(cfg.baseType.label + "（元）", fontSize = 12.sp) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun NumberRow(title: String, value: Double, range: ClosedFloatingPointRange<Float>, onChange: (Double) -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = TextMain, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Text(
                String.format("%.2f", value),
                color = Accent,
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace
            )
        }
        Slider(
            value = value.toFloat().coerceIn(range),
            onValueChange = { onChange(String.format("%.2f", it).toDouble()) },
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = Accent,
                activeTrackColor = Accent,
                inactiveTrackColor = PanelHi
            )
        )
    }
}

@Composable
private fun TimeChip(slot: TimeSlot, value: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(PanelHi)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(slot.label, color = TextDim, fontSize = 11.sp, modifier = Modifier.weight(1f))
        Text(value, color = TextMain, fontSize = 14.sp, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    Column {
        Text(label, color = TextDim, fontSize = 10.sp)
        Spacer(Modifier.height(2.dp))
        Text(value, color = TextMain, fontSize = 12.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun Tip(text: String) {
    Text(text, color = TextDim, fontSize = 11.sp, lineHeight = 17.sp)
    Spacer(Modifier.height(5.dp))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickDialog(initialMinuteOfDay: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val state = rememberTimePickerState(
        initialHour = initialMinuteOfDay / 60,
        initialMinute = initialMinuteOfDay % 60,
        is24Hour = true
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onConfirm(state.hour * 60 + state.minute) }) { Text("确定") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                TimePicker(state = state)
            }
        }
    )
}

private fun trimNumber(v: Double): String =
    if (v == v.toLong().toDouble()) v.toLong().toString() else String.format("%.2f", v)

private fun isIgnoringBattery(context: android.content.Context): Boolean {
    val pm = context.getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}
