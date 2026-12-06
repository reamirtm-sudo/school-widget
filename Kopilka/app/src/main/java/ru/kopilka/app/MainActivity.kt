package ru.kopilka.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.min

data class MoneyEntry(val id: Long, val amount: Int, val title: String, val date: Long)
data class SavingsGoal(
    val id: Long,
    var name: String,
    var target: Int,
    val entries: MutableList<MoneyEntry> = mutableListOf()
) {
    val balance: Int get() = entries.sumOf { it.amount }
}

class MainActivity : Activity() {
    private val denominations = intArrayOf(50, 100, 200, 500, 1000, 2000, 5000)
    private val goals = mutableListOf<SavingsGoal>()
    private var selectedGoalId: Long? = null
    private lateinit var root: LinearLayout
    private lateinit var prefs: android.content.SharedPreferences

    private val bg = Color.rgb(245, 242, 255)
    private val ink = Color.rgb(39, 34, 62)
    private val muted = Color.rgb(119, 111, 145)
    private val accent = Color.rgb(116, 94, 207)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(239, 235, 252)
        window.navigationBarColor = Color.rgb(239, 235, 252)
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        prefs = getSharedPreferences("kopilka-data-v2", MODE_PRIVATE)
        loadGoals()
        showHome()
    }

    override fun onBackPressed() {
        if (selectedGoalId != null) {
            showHome()
        } else {
            super.onBackPressed()
        }
    }

    private fun loadGoals() {
        goals.clear()
        val raw = prefs.getString("goals_json", null)
        if (raw != null) {
            try {
                val array = JSONArray(raw)
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val goal = SavingsGoal(
                        obj.optLong("id"),
                        obj.optString("name", "Новая цель"),
                        obj.optInt("target", 1000).coerceAtLeast(1)
                    )
                    val entries = obj.optJSONArray("entries") ?: JSONArray()
                    for (j in 0 until entries.length()) {
                        val item = entries.getJSONObject(j)
                        goal.entries.add(
                            MoneyEntry(
                                item.optLong("id"),
                                item.optInt("amount"),
                                item.optString("title", "Пополнение"),
                                item.optLong("date")
                            )
                        )
                    }
                    goals.add(goal)
                }
            } catch (_: Exception) {
                goals.clear()
            }
        }
        if (raw == null) {
            val oldPrefs = getSharedPreferences("kopilka-data", MODE_PRIVATE)
            val oldBalance = oldPrefs.getInt("balance", 0).coerceAtLeast(0)
            val first = SavingsGoal(
                1L,
                oldPrefs.getString("goalName", "Турник") ?: "Турник",
                oldPrefs.getInt("goalAmount", 2500).coerceAtLeast(1)
            )
            if (oldBalance > 0) {
                first.entries.add(MoneyEntry(System.nanoTime(), oldBalance, "Перенос из прежней копилки", System.currentTimeMillis()))
            }
            goals.add(first)
            goals.add(SavingsGoal(2L, "Уходовые средства", 3000))
            goals.add(SavingsGoal(3L, "Наушники", 3500))
            saveGoals()
        }
    }

    private fun saveGoals() {
        val array = JSONArray()
        goals.forEach { goal ->
            val obj = JSONObject()
            obj.put("id", goal.id)
            obj.put("name", goal.name)
            obj.put("target", goal.target)
            val entries = JSONArray()
            goal.entries.forEach { entry ->
                val item = JSONObject()
                item.put("id", entry.id)
                item.put("amount", entry.amount)
                item.put("title", entry.title)
                item.put("date", entry.date)
                entries.put(item)
            }
            obj.put("entries", entries)
            array.put(obj)
        }
        prefs.edit().putString("goals_json", array.toString()).apply()
    }

    private fun showHome() {
        selectedGoalId = null
        makeRoot()
        addHeader("ТВОИ ДЕНЬГИ — ТВОИ ПРАВИЛА", "Копилка", "Несколько целей. Один понятный план.")
        val total = goals.sumOf { it.balance }
        val summary = glassCard()
        summary.addView(label("ВСЕГО НАКОПЛЕНО", 11f, true, muted), matchWrap(0, 5))
        summary.addView(label(money(total) + " ₽", 34f, true, ink), matchWrap(0, 3))
        summary.addView(label(goals.size.toString() + " активных целей", 12f, false, muted), matchWrap())
        root.addView(summary, matchWrap(0, 18))

        val row = horizontal()
        row.addView(label("Мои цели", 20f, true, ink), LinearLayout.LayoutParams(0, dp(36), 1f))
        row.addView(pillButton("+ Новая цель") { showGoalEditor(null) })
        root.addView(row, matchWrap(0, 10))

        goals.forEach { goal ->
            val card = glassCard()
            val top = horizontal()
            val name = label(goal.name, 17f, true, ink)
            top.addView(name, LinearLayout.LayoutParams(0, dp(30), 1f))
            top.addView(label("Открыть  ›", 12f, true, accent))
            card.addView(top, matchWrap(0, 7))
            val percent = (goal.balance.toDouble() * 100.0 / goal.target).toInt().coerceIn(0, 100)
            card.addView(label(money(goal.balance) + " ₽  из  " + money(goal.target) + " ₽", 13f, false, muted), matchWrap(0, 8))
            card.addView(progressTrack(percent), LinearLayout.LayoutParams(-1, dp(8)))
            card.addView(label(percent.toString() + "% выполнено", 11f, true, accent).apply {
                setPadding(0, dp(8), 0, 0)
            }, matchWrap())
            card.setOnClickListener { showGoal(goal.id) }
            root.addView(card, matchWrap(0, 10))
        }

        root.addView(glassCard().apply {
            addView(label("Стеклянный интерфейс", 14f, true, ink), matchWrap(0, 4))
            addView(label("Полупрозрачные панели, мягкие блики и светлые контуры в стиле Liquid Glass.", 12f, false, muted), matchWrap())
        }, matchWrap(8, 14))
        root.addView(label("Данные сохраняются на этом телефоне", 11f, false, Color.rgb(158, 151, 177)).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(12))
        }, matchWrap())
    }

    private fun showGoal(id: Long) {
        val goal = goals.firstOrNull { it.id == id } ?: return
        selectedGoalId = id
        makeRoot()
        val nav = horizontal()
        nav.addView(pillButton("‹ Назад") { showHome() })
        nav.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        nav.addView(pillButton("Изменить") { showGoalEditor(goal) })
        root.addView(nav, matchWrap(0, 16))

        addHeader("МОЯ КОПИЛКА", goal.name, "Каждая цель хранит свои деньги отдельно.")
        val percent = (goal.balance.toDouble() * 100.0 / goal.target).toInt().coerceIn(0, 100)
        val summary = glassCard()
        summary.addView(label("НАКОПЛЕНО", 11f, true, muted), matchWrap(0, 4))
        summary.addView(label(money(goal.balance) + " ₽", 36f, true, ink), matchWrap(0, 5))
        summary.addView(label("из " + money(goal.target) + " ₽  ·  " + percent + "%", 13f, false, muted), matchWrap(0, 10))
        summary.addView(progressTrack(percent), LinearLayout.LayoutParams(-1, dp(9)))
        root.addView(summary, matchWrap(0, 12))

        root.addView(JarView(this, goal.balance), LinearLayout.LayoutParams(-1, dp(205)).apply {
            bottomMargin = dp(8)
        })

        root.addView(label("Добавить купюру", 19f, true, ink), matchWrap(0, 4))
        root.addView(label("Выбери номинал — он появится в истории", 12f, false, muted), matchWrap(0, 10))
        root.addView(denominationRow(denominations.sliceArray(0..3)), matchWrap(0, 7))
        root.addView(denominationRow(denominations.sliceArray(4..6)), matchWrap(0, 14))
        root.addView(pillButton("＋ Ввести сумму вручную") { showManualAdd(goal) }, matchWrap(0, 18))

        val historyHeader = horizontal()
        historyHeader.addView(label("История операций", 19f, true, ink), LinearLayout.LayoutParams(0, dp(34), 1f))
        historyHeader.addView(label(goal.entries.size.toString() + " записей", 11f, false, muted))
        root.addView(historyHeader, matchWrap(0, 8))

        if (goal.entries.isEmpty()) {
            root.addView(glassCard().apply {
                addView(label("Пока пусто", 14f, true, ink), matchWrap(0, 3))
                addView(label("Добавь первую купюру — она появится здесь. Каждую запись можно изменить или удалить.", 12f, false, muted), matchWrap())
            }, matchWrap(0, 12))
        } else {
            goal.entries.sortedByDescending { it.date }.forEach { entry ->
                val item = glassCard()
                val line = horizontal()
                val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                info.addView(label(entry.title, 14f, true, ink), matchWrap(0, 3))
                info.addView(label(java.text.SimpleDateFormat("d MMM, HH:mm", Locale("ru", "RU")).format(java.util.Date(entry.date)), 10f, false, muted))
                line.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
                line.addView(label("+" + money(entry.amount) + " ₽", 14f, true, accent).apply {
                    gravity = Gravity.CENTER_VERTICAL
                })
                item.addView(line, matchWrap())
                item.setOnClickListener { showEntryEditor(goal, entry) }
                root.addView(item, matchWrap(0, 8))
            }
        }

        root.addView(pillButton("Удалить эту цель") { confirmDeleteGoal(goal) }, matchWrap(12, 14))
    }

    private fun showGoalEditor(existing: SavingsGoal?) {
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
        }
        val name = EditText(this).apply {
            hint = "Например, велосипед"
            setSingleLine(true)
            setText(existing?.name ?: "")
        }
        val target = EditText(this).apply {
            hint = "Сумма цели в рублях"
            inputType = InputType.TYPE_CLASS_NUMBER
            setSingleLine(true)
            setText(if (existing != null) existing.target.toString() else "")
        }
        form.addView(name, matchWrap(0, 8))
        form.addView(target, matchWrap())
        AlertDialog.Builder(this)
            .setTitle(if (existing == null) "Новая цель" else "Изменить цель")
            .setView(form)
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Сохранить") { _, _ ->
                val n = name.text.toString().trim()
                val t = target.text.toString().toIntOrNull()
                if (n.isEmpty() || t == null || t !in 1..100000000) {
                    toastDialog("Проверь название и сумму цели.")
                } else if (existing == null) {
                    val newId = (goals.maxOfOrNull { it.id } ?: 0L) + 1L
                    val created = SavingsGoal(newId, n.take(32), t)
                    goals.add(created)
                    saveGoals()
                    showGoal(created.id)
                } else {
                    existing.name = n.take(32)
                    existing.target = t
                    saveGoals()
                    showGoal(existing.id)
                }
            }.show()
    }

    private fun showManualAdd(goal: SavingsGoal) {
        val input = EditText(this).apply {
            hint = "Сумма в рублях"
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        AlertDialog.Builder(this)
            .setTitle("Пополнить вручную")
            .setView(input)
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Добавить") { _, _ ->
                val amount = input.text.toString().toIntOrNull()
                if (amount == null || amount !in 1..10000000) toastDialog("Введи сумму от 1 до 10 000 000 ₽.")
                else addEntry(goal, amount, "Пополнение вручную")
            }.show()
    }

    private fun showEntryEditor(goal: SavingsGoal, entry: MoneyEntry) {
        val input = EditText(this).apply {
            hint = "Сумма в рублях"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(entry.amount.toString())
        }
        AlertDialog.Builder(this)
            .setTitle("Изменить пополнение")
            .setMessage(entry.title)
            .setView(input)
            .setNeutralButton("Удалить") { _, _ ->
                goal.entries.removeAll { it.id == entry.id }
                saveGoals()
                showGoal(goal.id)
            }
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Сохранить") { _, _ ->
                val amount = input.text.toString().toIntOrNull()
                if (amount == null || amount !in 1..10000000) toastDialog("Введи корректную сумму.")
                else {
                    val index = goal.entries.indexOfFirst { it.id == entry.id }
                    if (index >= 0) goal.entries[index] = entry.copy(amount = amount)
                    saveGoals()
                    showGoal(goal.id)
                }
            }.show()
    }

    private fun addEntry(goal: SavingsGoal, amount: Int, title: String) {
        if (goal.balance.toLong() + amount > Int.MAX_VALUE) {
            toastDialog("Слишком большая сумма.")
            return
        }
        goal.entries.add(MoneyEntry(System.nanoTime(), amount, title, System.currentTimeMillis()))
        saveGoals()
        showGoal(goal.id)
    }

    private fun confirmDeleteGoal(goal: SavingsGoal) {
        AlertDialog.Builder(this)
            .setTitle("Удалить цель?")
            .setMessage("Цель «" + goal.name + "» и её история операций будут удалены.")
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Удалить") { _, _ ->
                goals.removeAll { it.id == goal.id }
                saveGoals()
                showHome()
            }.show()
    }

    private fun denominationRow(values: IntArray): LinearLayout {
        val row = horizontal()
        values.forEach { value ->
            val chip = TextView(this).apply {
                text = money(value) + " ₽"
                textSize = 13f
                setTextColor(Color.rgb(91, 73, 164))
                gravity = Gravity.CENTER
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                background = glassDrawable(220, 22)
                setPadding(dp(4), dp(15), dp(4), dp(15))
                setOnClickListener {
                    val goal = goals.firstOrNull { it.id == selectedGoalId } ?: return@setOnClickListener
                    addEntry(goal, value, "Купюра " + money(value) + " ₽")
                }
            }
            row.addView(chip, LinearLayout.LayoutParams(0, dp(52), 1f).apply {
                if (row.childCount > 0) leftMargin = dp(6)
            })
        }
        return row
    }

    private fun addHeader(kicker: String, title: String, subtitle: String) {
        root.addView(label(kicker, 10f, true, muted).apply { letterSpacing = 0.12f }, matchWrap(0, 5))
        root.addView(label(title, 31f, true, ink), matchWrap(0, 3))
        root.addView(label(subtitle, 13f, false, muted), matchWrap(0, 16))
    }

    private fun makeRoot() {
        val scroll = ScrollView(this).apply {
            setFillViewport(true)
            setBackgroundColor(bg)
            clipToPadding = false
        }
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(19), dp(18), dp(19), dp(24))
        }
        scroll.addView(root)
        setContentView(scroll)
    }

    private fun glassCard(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(17), dp(15), dp(17), dp(15))
        background = glassDrawable(218, 24)
        elevation = dp(5).toFloat()
    }

    private fun glassDrawable(alpha: Int, radius: Int): GradientDrawable =
        GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(
                Color.argb(alpha, 255, 255, 255),
                Color.argb(190, 239, 234, 255),
                Color.argb(210, 255, 255, 255)
            )
        ).apply {
            cornerRadius = dp(radius).toFloat()
            setStroke(dp(1), Color.argb(205, 255, 255, 255))
        }

    private fun pillButton(text: String, action: () -> Unit): TextView =
        TextView(this).apply {
            this.text = text
            textSize = 12f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(accent)
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = glassDrawable(230, 18)
            elevation = dp(2).toFloat()
            setOnClickListener { action() }
        }

    private fun progressTrack(percent: Int): View {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            clipToOutline = true
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(Color.rgb(229, 224, 245))
            }
            if (percent > 0) {
                val fill = View(this@MainActivity).apply {
                    background = GradientDrawable(
                        GradientDrawable.Orientation.LEFT_RIGHT,
                        intArrayOf(Color.rgb(161, 143, 235), Color.rgb(105, 83, 198))
                    ).apply { cornerRadius = dp(20).toFloat() }
                }
                addView(fill, LinearLayout.LayoutParams(0, -1, percent.toFloat()))
            }
            if (percent < 100) {
                addView(View(this@MainActivity), LinearLayout.LayoutParams(0, 1, (100 - percent).toFloat()))
            }
        }
    }

    private fun horizontal() = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    private fun label(text: String, size: Float, bold: Boolean, textColor: Int): TextView =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(textColor)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

    private fun money(value: Int): String =
        String.format(Locale("ru", "RU"), "%,d", value).replace(',', ' ')

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun matchWrap(bottom: Int = 0, extraBottom: Int = 0) =
        LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(bottom + extraBottom) }

    private fun toastDialog(message: String) {
        AlertDialog.Builder(this).setMessage(message).setPositiveButton("ОК", null).show()
    }

    private inner class JarView(context: Context, private val amount: Int) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val d = resources.displayMetrics.density
            fun px(v: Float) = v * d
            val cx = width / 2f
            val w = min(width * 0.68f, px(250f))
            val l = cx - w / 2f
            val r = cx + w / 2f
            val t = px(15f)
            val b = height - px(12f)
            val path = Path().apply {
                moveTo(l + px(15f), t + px(14f))
                lineTo(r - px(15f), t + px(14f))
                cubicTo(r, t + px(14f), r, t + px(30f), r - px(5f), t + px(43f))
                lineTo(r - px(12f), b - px(18f))
                cubicTo(r - px(18f), b, r - px(28f), b, r - px(40f), b)
                lineTo(l + px(40f), b)
                cubicTo(l + px(28f), b, l + px(18f), b, l + px(12f), b - px(18f))
                lineTo(l + px(5f), t + px(43f))
                cubicTo(l, t + px(30f), l, t + px(14f), l + px(15f), t + px(14f))
                close()
            }
            paint.color = Color.argb(25, 82, 64, 140)
            canvas.drawRoundRect(RectF(l + px(10f), b - px(1f), r - px(10f), b + px(7f)), px(16f), px(16f), paint)
            paint.shader = LinearGradient(l, t, r, b,
                intArrayOf(Color.argb(205, 255, 255, 255), Color.argb(95, 220, 214, 249), Color.argb(175, 255, 255, 255)),
                null, Shader.TileMode.CLAMP)
            canvas.drawPath(path, paint)
            paint.shader = null
            canvas.save()
            canvas.clipPath(path)
            val count = min(15, if (amount > 0) ((amount + 149) / 150).coerceAtLeast(1) else 0)
            val colors = intArrayOf(Color.rgb(190, 225, 199), Color.rgb(190, 211, 239), Color.rgb(239, 218, 174), Color.rgb(217, 204, 239))
            val bw = w * 0.54f
            for (i in 0 until count) {
                val row = i / 3
                val col = i % 3
                val y = b - px(28f) - row * px(17f)
                val rect = RectF(cx - bw / 2f + (col - 1) * bw * 0.13f, y - px(23f), cx + bw / 2f + (col - 1) * bw * 0.13f, y)
                canvas.save()
                canvas.rotate((col - 1) * 3f, rect.centerX(), rect.centerY())
                paint.color = colors[i % colors.size]
                canvas.drawRoundRect(rect, px(4f), px(4f), paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = px(1f)
                paint.color = Color.argb(130, 88, 104, 119)
                canvas.drawRoundRect(rect, px(4f), px(4f), paint)
                paint.style = Paint.Style.FILL
                paint.color = Color.argb(155, 75, 88, 106)
                paint.textSize = px(12f)
                canvas.drawText("₽", rect.centerX() - px(4f), rect.centerY() + px(4f), paint)
                canvas.restore()
            }
            paint.color = Color.argb(55, 255, 255, 255)
            canvas.drawRoundRect(RectF(l + px(17f), t + px(40f), l + px(25f), b - px(25f)), px(5f), px(5f), paint)
            canvas.restore()
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = px(2f)
            paint.color = Color.argb(185, 157, 143, 215)
            canvas.drawPath(path, paint)
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(155, 255, 255, 255)
            canvas.drawOval(RectF(l + px(4f), t + px(5f), r - px(4f), t + px(27f)), paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = px(1.5f)
            paint.color = Color.argb(150, 178, 164, 225)
            canvas.drawOval(RectF(l + px(4f), t + px(5f), r - px(4f), t + px(27f)), paint)
            paint.style = Paint.Style.FILL
        }
    }
}
