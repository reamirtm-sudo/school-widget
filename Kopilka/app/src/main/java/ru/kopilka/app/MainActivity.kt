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
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale
import kotlin.math.min

class MainActivity : Activity() {
    private val denominations = intArrayOf(100, 500, 1000, 2000, 5000)
    private var balance = 0
    private var goalAmount = 2500
    private var goalName = "Турник"
    private var lastBill = 0

    private lateinit var preferences: android.content.SharedPreferences
    private lateinit var balanceText: TextView
    private lateinit var goalTitle: TextView
    private lateinit var goalAmountText: TextView
    private lateinit var progressText: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var jarView: JarView
    private lateinit var removeButton: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(245, 242, 255)
        window.navigationBarColor = Color.rgb(245, 242, 255)
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        preferences = getSharedPreferences("kopilka-data", MODE_PRIVATE)
        balance = preferences.getInt("balance", 0)
        goalAmount = preferences.getInt("goalAmount", 2500).coerceAtLeast(100)
        goalName = preferences.getString("goalName", "Турник") ?: "Турник"
        lastBill = preferences.getInt("lastBill", 0)

        buildScreen()
        render()
    }

    private fun buildScreen() {
        val scroll = ScrollView(this).apply {
            setFillViewport(true)
            setBackgroundColor(Color.rgb(245, 242, 255))
            clipToPadding = false
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(24))
        }
        scroll.addView(content)
        setContentView(scroll)

        content.addView(label("ТВОИ ДЕНЬГИ — ТВОЯ ЦЕЛЬ", 12f, true, color("#8175A8")).apply {
            letterSpacing = 0.08f
        }, matchWrap(0, 8))

        content.addView(label("Копилка", 32f, true, color("#24213A")), matchWrap(0, 4))
        content.addView(label("Собирай купюры и следи за прогрессом", 14f, false, color("#77718E")), matchWrap(0, 18))

        val balanceCard = card()
        balanceCard.addView(label("УЖЕ НАКОПЛЕНО", 11f, true, color("#8175A8")).apply {
            letterSpacing = 0.08f
        }, matchWrap(0, 6))
        balanceText = label("0 ₽", 36f, true, color("#28243E"))
        balanceCard.addView(balanceText, matchWrap(0, 4))
        balanceCard.addView(label("Только бумажные купюры · без монет", 12f, false, color("#88819E")), matchWrap())
        content.addView(balanceCard, matchWrap(0, 12))

        jarView = JarView(this)
        content.addView(jarView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(220)
        ).apply {
            topMargin = dp(2)
            bottomMargin = dp(8)
        })

        val goalCard = card()
        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        goalTitle = label(goalName, 18f, true, color("#2A2640"))
        titleRow.addView(goalTitle, LinearLayout.LayoutParams(0, dp(28), 1f))
        val editGoal = label("Изменить", 13f, true, color("#6E5AC8")).apply {
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = rounded("#F0ECFF", 14)
            setOnClickListener { showGoalDialog() }
        }
        titleRow.addView(editGoal)
        goalCard.addView(titleRow, matchWrap(0, 8))

        val amountsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        goalAmountText = label("0 ₽ из 2 500 ₽", 13f, false, color("#77718E"))
        progressText = label("0%", 13f, true, color("#6E5AC8"))
        amountsRow.addView(goalAmountText, LinearLayout.LayoutParams(0, dp(24), 1f))
        amountsRow.addView(progressText)
        goalCard.addView(amountsRow, matchWrap(0, 8))

        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            progressTintList = android.content.res.ColorStateList.valueOf(color("#8069DF"))
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(color("#E9E4F8"))
            minimumHeight = dp(10)
        }
        goalCard.addView(progressBar, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(10)
        ))
        content.addView(goalCard, matchWrap(0, 18))

        content.addView(label("Добавить купюру", 19f, true, color("#29253F")), matchWrap(0, 4))
        content.addView(label("Выбери номинал — сумма сразу попадёт в копилку", 13f, false, color("#817B96")), matchWrap(0, 12))

        val firstRow = denominationRow(denominations.sliceArray(0..2))
        val secondRow = denominationRow(denominations.sliceArray(3..4))
        content.addView(firstRow, matchWrap(0, 8))
        content.addView(secondRow, matchWrap(0, 12))

        removeButton = label("Убрать последнюю добавленную купюру", 13f, true, color("#70698A")).apply {
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = rounded("#ECE8F7", 16)
            setOnClickListener { removeLastBill() }
        }
        content.addView(removeButton, matchWrap(0, 14))

        val note = card()
        note.addView(label("Маленький совет", 14f, true, color("#423A65")), matchWrap(0, 4))
        note.addView(label("Откладывай даже небольшие суммы. Прогресс и баланс сохраняются на телефоне автоматически.", 12f, false, color("#77718E")), matchWrap())
        content.addView(note, matchWrap(0, 12))

        content.addView(label("Данные хранятся только на этом устройстве", 11f, false, color("#A19BB3")).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(6))
        }, matchWrap())
    }

    private fun denominationRow(values: IntArray): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            values.forEachIndexed { index, value ->
                val chip = label(formatMoney(value) + " ₽", 14f, true, color("#5D4BB0")).apply {
                    gravity = Gravity.CENTER
                    setPadding(dp(6), dp(15), dp(6), dp(15))
                    background = rounded("#FFFFFF", 16)
                    elevation = dp(2).toFloat()
                    setOnClickListener { addBill(value) }
                }
                addView(chip, LinearLayout.LayoutParams(0, dp(52), 1f).apply {
                    if (index > 0) leftMargin = dp(8)
                })
            }
            if (values.size == 2) {
                addView(View(this@MainActivity), LinearLayout.LayoutParams(0, dp(52), 1f).apply {
                    leftMargin = dp(8)
                })
            }
        }
    }

    private fun render() {
        balanceText.text = formatMoney(balance) + " ₽"
        goalTitle.text = goalName
        goalAmountText.text = formatMoney(balance) + " ₽ из " + formatMoney(goalAmount) + " ₽"
        val percent = ((balance.toDouble() / goalAmount.toDouble()) * 100.0).toInt().coerceIn(0, 100)
        progressText.text = percent.toString() + "%"
        progressBar.progress = percent
        jarView.amount = balance
        jarView.invalidate()
        removeButton.isEnabled = lastBill > 0 && balance >= lastBill
        removeButton.alpha = if (removeButton.isEnabled) 1f else 0.45f
    }

    private fun addBill(value: Int) {
        if (balance > Int.MAX_VALUE - value) return
        balance += value
        lastBill = value
        save()
        render()
    }

    private fun removeLastBill() {
        if (lastBill <= 0 || balance < lastBill) return
        balance -= lastBill
        lastBill = 0
        save()
        render()
    }

    private fun save() {
        preferences.edit()
            .putInt("balance", balance)
            .putInt("goalAmount", goalAmount)
            .putString("goalName", goalName)
            .putInt("lastBill", lastBill)
            .apply()
    }

    private fun showGoalDialog() {
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(8), dp(22), 0)
        }
        val nameInput = EditText(this).apply {
            hint = "Название цели"
            setSingleLine(true)
            setText(goalName)
        }
        val amountInput = EditText(this).apply {
            hint = "Сумма в рублях"
            inputType = InputType.TYPE_CLASS_NUMBER
            setSingleLine(true)
            setText(goalAmount.toString())
        }
        form.addView(nameInput, matchWrap(0, 8))
        form.addView(amountInput, matchWrap())
        AlertDialog.Builder(this)
            .setTitle("Моя цель")
            .setView(form)
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Сохранить") { _, _ ->
                val newName = nameInput.text.toString().trim()
                val newAmount = amountInput.text.toString().toIntOrNull()
                if (newName.isNotEmpty()) goalName = newName.take(28)
                if (newAmount != null && newAmount in 100..100000000) goalAmount = newAmount
                save()
                render()
            }
            .show()
    }

    private fun formatMoney(value: Int): String =
        String.format(Locale("ru", "RU"), "%,d", value).replace(',', ' ')

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(18), dp(17), dp(18), dp(17))
        background = rounded("#FFFFFF", 22)
        elevation = dp(3).toFloat()
    }

    private fun label(text: String, size: Float, bold: Boolean, textColor: Int): TextView =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(textColor)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

    private fun rounded(hex: String, radius: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(color(hex))
            cornerRadius = dp(radius).toFloat()
        }

    private fun color(hex: String): Int = Color.parseColor(hex)

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun matchWrap(bottom: Int = 0, extraBottom: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = dp(bottom + extraBottom)
        }

    private inner class JarView(context: Context) : View(context) {
        var amount: Int = 0
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val density = resources.displayMetrics.density
            fun d(value: Float) = value * density

            val center = width / 2f
            val jarWidth = min(width * 0.70f, d(270f))
            val left = center - jarWidth / 2f
            val right = center + jarWidth / 2f
            val top = d(22f)
            val bottom = height - d(16f)
            val body = RectF(left, top + d(8f), right, bottom)
            val jarPath = Path().apply {
                moveTo(left + d(14f), body.top)
                lineTo(right - d(14f), body.top)
                cubicTo(right - d(4f), body.top, right, body.top + d(10f), right, body.top + d(22f))
                lineTo(right - d(9f), body.bottom - d(17f))
                cubicTo(right - d(11f), body.bottom - d(5f), right - d(21f), body.bottom, right - d(34f), body.bottom)
                lineTo(left + d(34f), body.bottom)
                cubicTo(left + d(21f), body.bottom, left + d(11f), body.bottom - d(5f), left + d(9f), body.bottom - d(17f))
                lineTo(left, body.top + d(22f))
                cubicTo(left, body.top + d(10f), left + d(4f), body.top, left + d(14f), body.top)
                close()
            }

            paint.color = Color.argb(24, 73, 56, 130)
            canvas.drawRoundRect(RectF(left + d(8f), bottom - d(3f), right - d(8f), bottom + d(7f)), d(18f), d(18f), paint)

            paint.shader = LinearGradient(
                left, top, right, bottom,
                intArrayOf(Color.rgb(255, 255, 255), Color.rgb(224, 218, 250), Color.rgb(250, 248, 255)),
                null, Shader.TileMode.CLAMP
            )
            paint.alpha = 210
            canvas.drawPath(jarPath, paint)
            paint.shader = null
            paint.alpha = 255

            canvas.save()
            canvas.clipPath(jarPath)
            val count = min(12, if (amount > 0) ((amount + 199) / 200).coerceAtLeast(1) else 0)
            val billColors = intArrayOf(
                Color.rgb(190, 225, 199),
                Color.rgb(190, 211, 239),
                Color.rgb(239, 218, 174),
                Color.rgb(217, 204, 239),
                Color.rgb(194, 224, 220)
            )
            val billWidth = jarWidth * 0.55f
            val billHeight = d(27f)
            for (i in 0 until count) {
                val row = i / 3
                val col = i % 3
                val shift = (col - 1) * billWidth * 0.16f
                val y = bottom - d(34f) - row * d(19f)
                val bill = RectF(center - billWidth / 2f + shift, y - billHeight, center + billWidth / 2f + shift, y)
                canvas.save()
                canvas.rotate((col - 1) * 3.2f, bill.centerX(), bill.centerY())
                paint.color = billColors[i % billColors.size]
                canvas.drawRoundRect(bill, d(5f), d(5f), paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = d(1f)
                paint.color = Color.argb(125, 92, 116, 121)
                canvas.drawRoundRect(bill, d(5f), d(5f), paint)
                paint.style = Paint.Style.FILL
                paint.color = Color.argb(150, 73, 95, 105)
                paint.textSize = d(13f)
                paint.typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
                canvas.drawText("₽", bill.centerX() - d(4f), bill.centerY() + d(4f), paint)
                canvas.restore()
            }

            paint.color = Color.argb(45, 255, 255, 255)
            canvas.drawRoundRect(RectF(left + d(15f), body.top + d(17f), left + d(23f), body.bottom - d(24f)), d(5f), d(5f), paint)
            canvas.drawRoundRect(RectF(right - d(22f), body.top + d(25f), right - d(17f), body.bottom - d(34f)), d(4f), d(4f), paint)
            canvas.restore()

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = d(2f)
            paint.color = Color.argb(175, 151, 139, 202)
            canvas.drawPath(jarPath, paint)
            paint.style = Paint.Style.FILL

            paint.color = Color.argb(125, 255, 255, 255)
            canvas.drawOval(RectF(left + d(4f), top, right - d(4f), top + d(19f)), paint)
            paint.color = Color.argb(150, 177, 165, 221)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = d(2f)
            canvas.drawOval(RectF(left + d(4f), top, right - d(4f), top + d(19f)), paint)
            paint.style = Paint.Style.FILL
        }
    }
}
