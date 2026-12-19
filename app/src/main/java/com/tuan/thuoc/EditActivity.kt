package com.tuan.thuoc

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.time.LocalDate
import java.util.UUID

class EditActivity : AppCompatActivity() {

    private var med: Med? = null
    private val times = mutableListOf<String>()
    private val dayBoxes = mutableListOf<CheckBox>()
    private var startDate: LocalDate = LocalDate.now()

    private lateinit var nameEt: EditText
    private lateinit var doseEt: EditText
    private lateinit var timesBox: LinearLayout
    private lateinit var typeSp: Spinner
    private lateinit var intervalEt: EditText
    private lateinit var intervalRow: LinearLayout
    private lateinit var daysRow: LinearLayout
    private lateinit var startBtn: Button
    private lateinit var activeCb: CheckBox

    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()
    private fun label(s: String): TextView {
        val t = TextView(this)
        t.text = s
        t.textSize = 16f
        t.setPadding(0, dp(14), 0, dp(4))
        return t
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getStringExtra("id")
        med = if (id != null) Store.loadMeds(this).firstOrNull { it.id == id } else null
        title = if (med == null) "Thêm thuốc" else "Sửa thuốc"

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(16), dp(16), dp(16), dp(24))

        col.addView(label("Tên thuốc"))
        nameEt = EditText(this)
        nameEt.hint = "Ví dụ: Amlodipin"
        nameEt.inputType = InputType.TYPE_CLASS_TEXT
        col.addView(nameEt)

        col.addView(label("Liều lượng"))
        doseEt = EditText(this)
        doseEt.hint = "Ví dụ: 1 viên / 5mg"
        col.addView(doseEt)

        col.addView(label("Giờ uống"))
        timesBox = LinearLayout(this)
        timesBox.orientation = LinearLayout.VERTICAL
        col.addView(timesBox)
        val addTime = Button(this)
        addTime.text = "+ Thêm giờ"
        addTime.setOnClickListener {
            TimePickerDialog(this, { _, h, m ->
                val s = String.format("%02d:%02d", h, m)
                if (!times.contains(s)) {
                    times.add(s)
                    times.sort()
                    refreshTimes()
                }
            }, 8, 0, true).show()
        }
        col.addView(addTime)

        col.addView(label("Lặp lại"))
        typeSp = Spinner(this)
        typeSp.adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item,
            arrayOf("Hằng ngày", "Mỗi N ngày (ví dụ 3 ngày 1 lần)", "Theo thứ trong tuần")
        )
        col.addView(typeSp)

        intervalRow = LinearLayout(this)
        intervalRow.orientation = LinearLayout.HORIZONTAL
        val il = TextView(this)
        il.text = "Cách mỗi (ngày): "
        intervalEt = EditText(this)
        intervalEt.inputType = InputType.TYPE_CLASS_NUMBER
        intervalEt.setText("3")
        intervalRow.addView(il)
        intervalRow.addView(intervalEt, LinearLayout.LayoutParams(dp(80), LinearLayout.LayoutParams.WRAP_CONTENT))
        col.addView(intervalRow)

        daysRow = LinearLayout(this)
        daysRow.orientation = LinearLayout.HORIZONTAL
        DAY_LABELS.forEach { s ->
            val cb = CheckBox(this)
            cb.text = s
            cb.textSize = 12f
            dayBoxes.add(cb)
            daysRow.addView(cb, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        col.addView(daysRow)

        typeSp.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, rid: Long) = updateRepeatUi()
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }

        col.addView(label("Ngày bắt đầu"))
        startBtn = Button(this)
        startBtn.setOnClickListener {
            DatePickerDialog(this, { _, y, mo, d ->
                startDate = LocalDate.of(y, mo + 1, d)
                startBtn.text = fmtDate(startDate)
            }, startDate.year, startDate.monthValue - 1, startDate.dayOfMonth).show()
        }
        col.addView(startBtn)

        activeCb = CheckBox(this)
        activeCb.text = "Đang bật nhắc"
        activeCb.isChecked = true
        col.addView(activeCb)

        val save = Button(this)
        save.text = "Lưu"
        save.setOnClickListener { save() }
        col.addView(save, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(20) })

        if (med != null) {
            val del = Button(this)
            del.text = "Xóa thuốc này"
            del.setOnClickListener { confirmDelete() }
            col.addView(del)
        }

        val sv = ScrollView(this)
        sv.addView(col)
        setContentView(sv)

        med?.let { m ->
            nameEt.setText(m.name)
            doseEt.setText(m.dose)
            times.addAll(m.times)
            times.sort()
            typeSp.setSelection(m.repeatType)
            intervalEt.setText(m.interval.toString())
            m.weekdays.forEach { if (it in 1..7) dayBoxes[it - 1].isChecked = true }
            startDate = LocalDate.parse(m.startDate)
            activeCb.isChecked = m.active
        }
        startBtn.text = fmtDate(startDate)
        refreshTimes()
        updateRepeatUi()
    }

    private fun fmtDate(d: LocalDate) = "%02d/%02d/%d".format(d.dayOfMonth, d.monthValue, d.year)

    private fun updateRepeatUi() {
        val t = typeSp.selectedItemPosition
        intervalRow.visibility = if (t == 1) View.VISIBLE else View.GONE
        daysRow.visibility = if (t == 2) View.VISIBLE else View.GONE
    }

    private fun refreshTimes() {
        timesBox.removeAllViews()
        times.toList().forEach { t ->
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            val tv = TextView(this)
            tv.text = t
            tv.textSize = 18f
            val del = Button(this)
            del.text = "Xóa"
            del.setOnClickListener { times.remove(t); refreshTimes() }
            row.addView(tv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(del)
            timesBox.addView(row)
        }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun save() {
        val name = nameEt.text.toString().trim()
        if (name.isEmpty()) { toast("Hãy nhập tên thuốc"); return }
        if (times.isEmpty()) { toast("Hãy thêm ít nhất một giờ uống"); return }
        val type = typeSp.selectedItemPosition
        val interval = intervalEt.text.toString().toIntOrNull() ?: 0
        if (type == 1 && interval < 1) { toast("Số ngày phải từ 1 trở lên"); return }
        val days = dayBoxes.indices.filter { dayBoxes[it].isChecked }.map { it + 1 }.toMutableList()
        if (type == 2 && days.isEmpty()) { toast("Hãy chọn ít nhất một thứ"); return }

        val nm = Med(
            id = med?.id ?: UUID.randomUUID().toString(),
            name = name,
            dose = doseEt.text.toString().trim(),
            times = times.toMutableList(),
            repeatType = type,
            interval = interval.coerceAtLeast(1),
            weekdays = days,
            startDate = startDate.toString(),
            active = activeCb.isChecked
        )
        val list = Store.loadMeds(this)
        val idx = list.indexOfFirst { it.id == nm.id }
        if (idx >= 0) list[idx] = nm else list.add(nm)
        Store.saveMeds(this, list)
        Scheduler.rescheduleAll(this)
        finish()
    }

    private fun confirmDelete() {
        AlertDialog.Builder(this)
            .setMessage("Xóa thuốc này và các nhắc nhở của nó?")
            .setPositiveButton("Xóa") { _, _ ->
                val list = Store.loadMeds(this)
                list.removeAll { it.id == med?.id }
                Store.saveMeds(this, list)
                Scheduler.rescheduleAll(this)
                finish()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }
}
