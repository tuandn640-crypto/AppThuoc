package com.tuan.thuoc

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var content: FrameLayout
    private var tab = 0
    private var day: LocalDate = LocalDate.now()
    private val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    private val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "Nhắc uống thuốc"
        Notifier.createChannel(this)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        content = FrameLayout(this)
        root.addView(content, LinearLayout.LayoutParams(MATCH, 0, 1f))

        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.HORIZONTAL
        listOf("Hôm nay", "Thuốc", "Thống kê").forEachIndexed { i, t ->
            val b = Button(this)
            b.text = t
            b.setOnClickListener {
                tab = i
                if (i == 0) day = LocalDate.now()
                render()
            }
            bar.addView(b, LinearLayout.LayoutParams(0, WRAP, 1f))
        }
        root.addView(bar, LinearLayout.LayoutParams(MATCH, WRAP))
        setContentView(root)
        Scheduler.rescheduleAll(this)
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        content.removeAllViews()
        val v = when (tab) {
            0 -> buildToday()
            1 -> buildMeds()
            else -> buildStats()
        }
        content.addView(v)
    }

    // ---------- helpers ----------
    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()

    private fun column(): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        l.setPadding(dp(16), dp(16), dp(16), dp(16))
        return l
    }

    private fun scroll(v: View): View {
        val s = ScrollView(this)
        s.addView(v)
        return s
    }

    private fun tv(s: String, size: Float = 16f, bold: Boolean = false): TextView {
        val t = TextView(this)
        t.text = s
        t.textSize = size
        if (bold) t.setTypeface(t.typeface, Typeface.BOLD)
        t.setPadding(0, dp(6), 0, dp(6))
        return t
    }

    private fun pct(done: Int, total: Int) = if (total == 0) "–" else "${done * 100 / total}%"

    // ---------- Tab 1: Hôm nay / theo ngày ----------
    private fun buildToday(): View {
        val meds = Store.loadMeds(this)
        val taken = Store.loadTaken(this)
        val col = column()

        val nav = LinearLayout(this)
        nav.gravity = Gravity.CENTER_VERTICAL
        val prev = Button(this)
        prev.text = "‹"
        prev.setOnClickListener { day = day.minusDays(1); render() }
        val next = Button(this)
        next.text = "›"
        next.setOnClickListener { day = day.plusDays(1); render() }
        val label = tv(
            day.format(DateTimeFormatter.ofPattern("EEEE, dd/MM/yyyy", Locale("vi"))),
            18f, true
        )
        label.gravity = Gravity.CENTER
        nav.addView(prev)
        nav.addView(label, LinearLayout.LayoutParams(0, WRAP, 1f))
        nav.addView(next)
        col.addView(nav)

        val doses = Store.dosesFor(meds, day)
        val now = LocalDateTime.now()
        if (doses.isEmpty()) {
            col.addView(tv("Không có thuốc cần uống trong ngày này."))
        } else {
            val done = doses.count { taken.containsKey(it.key) }
            col.addView(tv("Đã uống $done/${doses.size} liều", 15f))
        }

        doses.forEach { d ->
            val isTaken = taken.containsKey(d.key)
            val late = !isTaken && d.dateTime.isBefore(now)
            val cb = CheckBox(this)
            cb.text = "${d.time}   ${d.med.name}" +
                (if (d.med.dose.isNotBlank()) " (${d.med.dose})" else "") +
                (if (late) "   – chưa uống" else "")
            cb.textSize = 17f
            cb.isChecked = isTaken
            if (late) cb.setTextColor(Color.RED)
            cb.isEnabled = !d.date.isAfter(LocalDate.now())
            cb.setOnCheckedChangeListener { _, checked ->
                Store.setTaken(this, d.key, checked)
                render()
            }
            col.addView(cb, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(6) })
        }
        return scroll(col)
    }

    // ---------- Tab 2: Danh sách thuốc ----------
    private fun buildMeds(): View {
        val col = column()
        val add = Button(this)
        add.text = "+ Thêm thuốc"
        add.setOnClickListener { startActivity(Intent(this, EditActivity::class.java)) }
        col.addView(add)

        val meds = Store.loadMeds(this)
        if (meds.isEmpty()) col.addView(tv("Chưa có thuốc nào."))
        meds.forEach { m ->
            val line1 = m.name + if (m.dose.isNotBlank()) " (${m.dose})" else ""
            val line2 = m.times.sorted().joinToString(", ") + " • " + m.repeatText() +
                if (!m.active) " • TẠM DỪNG" else ""
            val t = tv("$line1\n$line2", 16f)
            t.setPadding(dp(10), dp(12), dp(10), dp(12))
            t.setBackgroundColor(0x14000000)
            t.setOnClickListener {
                startActivity(Intent(this, EditActivity::class.java).putExtra("id", m.id))
            }
            col.addView(t, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) })
        }

        val batt = Button(this)
        batt.text = "Cho phép chạy nền (pin)"
        batt.setOnClickListener {
            try {
                startActivity(
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))
                )
            } catch (e: Exception) {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
        }
        val help = Button(this)
        help.text = "Hướng dẫn cho điện thoại vivo"
        help.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Để nhắc đúng giờ trên vivo")
                .setMessage(
                    "1. Cài đặt > Pin > Mức tiêu thụ pin nền (hoặc Quản lý nền): chọn \"Nhắc uống thuốc\" > Cho phép hoạt động nền / Không hạn chế.\n\n" +
                    "2. Cài đặt > Ứng dụng > Quyền > Tự khởi động: bật cho \"Nhắc uống thuốc\".\n\n" +
                    "3. Cài đặt > Thông báo: bật cho ứng dụng, cho phép hiện trên màn hình khóa và có âm thanh.\n\n" +
                    "4. Trong màn hình đa nhiệm, giữ thẻ ứng dụng > khóa (biểu tượng ổ khóa) để không bị dọn dẹp."
                )
                .setPositiveButton("Đã hiểu", null)
                .show()
        }
        col.addView(batt, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(24) })
        col.addView(help)
        return scroll(col)
    }

    // ---------- Tab 3: Thống kê ----------
    private fun buildStats(): View {
        val col = column()
        val meds = Store.loadMeds(this)
        val taken = Store.loadTaken(this)
        val today = LocalDate.now()
        val now = LocalDateTime.now()

        fun count(from: LocalDate, to: LocalDate, only: Med? = null): Pair<Int, Int> {
            var done = 0
            var total = 0
            var d = from
            while (!d.isAfter(to)) {
                Store.dosesFor(if (only != null) listOf(only) else meds, d).forEach { x ->
                    val t = taken.containsKey(x.key)
                    if (t || x.dateTime.isBefore(now)) {
                        total++
                        if (t) done++
                    }
                }
                d = d.plusDays(1)
            }
            return Pair(done, total)
        }

        val w = count(today.minusDays(6), today)
        val m = count(today.minusDays(29), today)
        col.addView(tv("Tỷ lệ uống thuốc đúng", 18f, true))
        col.addView(tv("7 ngày qua: ${pct(w.first, w.second)}  (${w.first}/${w.second} liều)"))
        col.addView(tv("30 ngày qua: ${pct(m.first, m.second)}  (${m.first}/${m.second} liều)"))

        // chuỗi ngày liên tiếp uống đủ
        var streak = 0
        var d = today
        for (i in 0..365) {
            val (a, b) = count(d, d)
            if (b == 0) { d = d.minusDays(1); continue }
            if (a == b) streak++
            else if (d != today) break
            d = d.minusDays(1)
        }
        col.addView(tv("Chuỗi ngày uống đủ liên tiếp: $streak ngày"))

        col.addView(tv("7 ngày gần nhất", 18f, true))
        val fmt = DateTimeFormatter.ofPattern("dd/MM")
        for (i in 6 downTo 0) {
            val dd = today.minusDays(i.toLong())
            val (a, b) = count(dd, dd)
            val n = if (b == 0) 0 else a * 10 / b
            val bar = "█".repeat(n) + "░".repeat(10 - n)
            col.addView(tv("${dd.format(fmt)}   $bar   $a/$b", 15f))
        }

        col.addView(tv("Theo từng loại thuốc (30 ngày)", 18f, true))
        if (meds.isEmpty()) col.addView(tv("Chưa có dữ liệu."))
        meds.forEach { med ->
            val (a, b) = count(today.minusDays(29), today, med)
            col.addView(tv("${med.name}: ${pct(a, b)}  ($a/$b)"))
        }
        return scroll(col)
    }
}
