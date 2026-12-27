package com.example.ui

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.formatAmount
import com.example.data.formatAmountValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

private const val PAGE_W = 595
private const val PAGE_H = 842
private const val MARGIN = 36f
private const val CONTENT_W = PAGE_W - MARGIN * 2f

suspend fun generateReportPdfUri(
    context: Context,
    snapshot: MonthlyReportSnapshot
): Result<Uri> = withContext(Dispatchers.IO) {
    runCatching {
        val document = PdfDocument()
        try {
            val writer = PdfPageWriter(document)
            var sectionNumber = 1
            writer.drawHeader(snapshot)
            writer.drawKpiStrip(snapshot)
            writer.drawAdviceSection(snapshot, sectionNumber++)
            writer.drawBudgetSection(snapshot, sectionNumber++)
            if (snapshot.enableSavings) {
                writer.drawSavingsSection(snapshot, sectionNumber++)
            }
            writer.drawHistoryTrendsSection(snapshot, sectionNumber++)
            writer.drawRoutineSection(snapshot, sectionNumber)
            writer.finish()

            val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
            val safeMonth = snapshot.activeMonthKey.replace(Regex("[^0-9A-Za-z_-]"), "_")
            val outFile = File(reportsDir, "Rapport_Budget_$safeMonth.pdf")
            FileOutputStream(outFile).use { fos ->
                document.writeTo(fos)
            }

            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
        } finally {
            document.close()
        }
    }
}

fun shareReportPdf(context: Context, uri: Uri, monthLabel: String) {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, "Rapport financier — $monthLabel")
        putExtra(Intent.EXTRA_TEXT, "Voici le rapport financier à date ($monthLabel).")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(shareIntent, "Partager le rapport PDF")
    chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(chooser)
}

private class PdfPageWriter(private val document: PdfDocument) {
    private var pageNumber = 0
    private var currentPage: PdfDocument.Page? = null
    private lateinit var canvas: Canvas
    private var cursorY = MARGIN

    private val colorPrimary = Color.rgb(33, 85, 165)
    private val colorGreen = Color.rgb(46, 125, 50)
    private val colorRed = Color.rgb(198, 40, 40)
    private val colorOrange = Color.rgb(230, 81, 0)
    private val colorText = Color.rgb(28, 32, 38)
    private val colorMuted = Color.rgb(104, 112, 124)
    private val colorSurface = Color.rgb(245, 247, 250)
    private val colorBorder = Color.rgb(220, 225, 232)

    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colorText
        textSize = 18f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colorPrimary
        textSize = 11.5f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colorText
        textSize = 9.5f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }
    private val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colorText
        textSize = 9.5f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colorMuted
        textSize = 8.5f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.8f
        color = colorBorder
    }

    init {
        startNewPage()
    }

    private fun startNewPage() {
        currentPage?.let { document.finishPage(it) }
        pageNumber += 1
        val info = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create()
        val page = document.startPage(info)
        currentPage = page
        canvas = page.canvas
        cursorY = MARGIN
    }

    private fun ensureSpace(neededHeight: Float) {
        if (cursorY + neededHeight > PAGE_H - MARGIN - 16f) {
            drawFooter()
            startNewPage()
        }
    }

    private fun drawFooter() {
        val footerPaint = Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT; textSize = 8f }
        canvas.drawText("Page $pageNumber", PAGE_W - MARGIN, PAGE_H - 18f, footerPaint)
    }

    fun finish() {
        drawFooter()
        currentPage?.let { document.finishPage(it) }
        currentPage = null
    }

    fun drawHeader(s: MonthlyReportSnapshot) {
        canvas.drawText("Rapport financier", MARGIN, cursorY + 16f, titlePaint)
        val rightMuted = Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("Édité le ${s.generatedDateLabel}", PAGE_W - MARGIN, cursorY + 14f, rightMuted)
        cursorY += 24f
        canvas.drawText("${s.profileName}  •  Période : ${s.activeMonthLabel}", MARGIN, cursorY + 8f, mutedPaint)
        cursorY += 16f
        val accentLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorPrimary; strokeWidth = 1.6f }
        canvas.drawLine(MARGIN, cursorY, PAGE_W - MARGIN, cursorY, accentLine)
        cursorY += 14f
    }

    fun drawKpiStrip(s: MonthlyReportSnapshot) {
        ensureSpace(58f)
        val cardH = 48f

        val netAfterMargin = s.previsionnelFinDeMois - (s.incomeBudgeted * 0.20)
        val dispoVal = when {
            !s.hasCheckingBalance -> "Non défini"
            s.checkingBalance < 0.0 -> "Découvert"
            netAfterMargin < 0.0 -> "Sous marge"
            s.disponibleLibre < 0.0 -> "0 €"
            else -> formatAmount(s.disponibleLibre, decimals = false)
        }
        val dispoCol = when {
            !s.hasCheckingBalance -> colorMuted
            s.checkingBalance < 0.0 -> colorRed
            s.disponibleLibre < 0.0 -> colorOrange
            else -> colorGreen
        }
        val routineCol = when (s.routineStatus) {
            RoutineStatus.VALIDATED -> colorGreen
            RoutineStatus.IN_PROGRESS -> colorOrange
            RoutineStatus.TODO -> colorMuted
        }

        val items = buildList {
            add(Triple("Disponible sans risque", dispoVal, dispoCol))
            if (s.enableSavings) {
                add(Triple("Patrimoine d'épargne", formatAmount(s.totalSavings, decimals = false), colorPrimary))
            }
            add(Triple("Routine (${s.activeMonthLabel})", s.routineStatus.label, routineCol))
        }
        val cardW = (CONTENT_W - 8f * (items.size - 1)) / items.size.toFloat()

        items.forEachIndexed { idx, (label, value, color) ->
            val left = MARGIN + idx * (cardW + 8f)
            val rect = RectF(left, cursorY, left + cardW, cursorY + cardH)
            fillPaint.color = colorSurface
            canvas.drawRoundRect(rect, 8f, 8f, fillPaint)
            canvas.drawRoundRect(rect, 8f, 8f, strokePaint)

            canvas.drawText(truncateText(label, mutedPaint, cardW - 16f), left + 10f, cursorY + 17f, mutedPaint)
            val valPaint = Paint(boldPaint).apply { textSize = 13f; this.color = color }
            canvas.drawText(value, left + 10f, cursorY + 36f, valPaint)
        }
        cursorY += cardH + 16f
    }

    private fun drawSectionHeader(title: String, rightNote: String? = null) {
        ensureSpace(26f)
        canvas.drawText(title, MARGIN, cursorY + 11f, sectionPaint)
        if (!rightNote.isNullOrBlank()) {
            val rp = Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText(rightNote, PAGE_W - MARGIN, cursorY + 11f, rp)
        }
        cursorY += 16f
        canvas.drawLine(MARGIN, cursorY, PAGE_W - MARGIN, cursorY, strokePaint)
        cursorY += 10f
    }

    private fun drawKeyValueRow(label: String, value: String, valueColor: Int = colorText, bold: Boolean = false) {
        ensureSpace(16f)
        val lp = if (bold) boldPaint else bodyPaint
        val vp = Paint(if (bold) boldPaint else bodyPaint).apply {
            textAlign = Paint.Align.RIGHT
            color = valueColor
        }
        canvas.drawText(truncateText(label, lp, CONTENT_W * 0.65f), MARGIN + 4f, cursorY + 10f, lp)
        canvas.drawText(value, PAGE_W - MARGIN - 4f, cursorY + 10f, vp)
        cursorY += 15f
    }

    fun drawBudgetSection(s: MonthlyReportSnapshot, sectionNum: Int) {
        drawSectionHeader("$sectionNum. Budget (${s.activeMonthLabel})", if (s.hasRealizedData) "Prévu / Réalisé" else "Budget prévu")

        val incText = if (s.hasRealizedData) {
            "${formatAmount(s.incomeBudgeted, false)} prévu  •  ${formatAmount(s.incomeRealized, false)} réel"
        } else {
            formatAmount(s.incomeBudgeted, false)
        }
        val expText = if (s.hasRealizedData) {
            "${formatAmount(s.expenseBudgeted, false)} prévu  •  ${formatAmount(s.expenseRealized, false)} réel"
        } else {
            formatAmount(s.expenseBudgeted, false)
        }
        val netValue = if (s.hasRealizedData) s.realizedNet else s.plannedNet
        val netLabel = if (s.hasRealizedData) "Solde mensuel réalisé" else "Marge budgétaire mensuelle"

        drawKeyValueRow("Revenus", incText, colorGreen)
        drawKeyValueRow("Dépenses", expText, colorRed)
        drawKeyValueRow(
            netLabel,
            "${if (netValue > 0) "+" else ""}${formatAmount(netValue, false)}",
            if (netValue >= 0) colorGreen else colorRed,
            bold = true
        )

        if (s.hasRealizedData && s.categoryRows.isNotEmpty()) {
            cursorY += 4f
            s.categoryRows.take(5).forEach { cat ->
                val tag = if (cat.isCredit) "Revenu" else "Dépense"
                val detail = "${formatAmount(cat.realized, false)} / ${formatAmount(cat.budgeted, false)}"
                drawKeyValueRow("  • ${cat.name} ($tag)", detail, colorMuted)
            }
        }
        cursorY += 8f
    }

    fun drawSavingsSection(s: MonthlyReportSnapshot, sectionNum: Int) {
        val headerTitle = if (s.enableGoals) "$sectionNum. Épargne, Projets & provisions" else "$sectionNum. Épargne"
        val rightNote = if (s.enableGoals) {
            "Épargne requise : ${formatAmountValue(s.totalMonthlyEffort, false)} €/m"
        } else {
            formatAmount(s.totalSavings, false)
        }
        drawSectionHeader(headerTitle, rightNote)
        drawKeyValueRow("Épargne totale", formatAmount(s.totalSavings, false), colorPrimary, bold = true)
        drawKeyValueRow("Disponible immédiatement", formatAmount(s.immediateSavings, false), colorGreen)
        if (s.lockedSavings > 0.01) {
            drawKeyValueRow("Épargne bloquée", formatAmount(s.lockedSavings, false), colorMuted)
        }
        if (s.enableGoals && s.hasSmoothedCushion) {
            drawKeyValueRow("Épargne de précaution", "Lissée sur $CUSHION_SMOOTHING_MONTHS mois", colorMuted)
        }
        if (s.enableGoals && s.overdueGoalsCount > 0) {
            drawKeyValueRow(
                "Échéances dépassées (${s.overdueGoalsCount})",
                "${formatAmount(s.overdueTotal, false)} inclus en entier",
                colorRed
            )
        }

        if (s.accountRows.isNotEmpty()) {
            cursorY += 3f
            s.accountRows.take(5).forEach { acc ->
                val lockedNote = if (acc.lockedBalance > 0.01) " (dont ${formatAmount(acc.lockedBalance, false)} bloqué)" else ""
                drawKeyValueRow("  • ${acc.name}", "${formatAmount(acc.totalBalance, false)}$lockedNote", colorText)
            }
        }
        if (s.enableGoals && s.goalEfforts.isNotEmpty()) {
            cursorY += 3f
            s.goalEfforts.take(5).forEach { eff ->
                val g = eff.goalFunding.goal
                val pct = if (eff.goalFunding.totalTargetWithMargin > 0) {
                    ((eff.goalFunding.fundedAmount / eff.goalFunding.totalTargetWithMargin) * 100).toInt().coerceIn(0, 100)
                } else 0
                val effortTag = when {
                    eff.remainingToFund <= 0.01 -> "100 % financé"
                    eff.isOverdue -> "$pct % • Dépassé (${formatAmount(eff.remainingToFund, false)})"
                    eff.isCushionSmoothed -> "$pct % • ${formatAmountValue(eff.monthlyAmount, false)} €/m (12m)"
                    else -> "$pct % • ${formatAmountValue(eff.monthlyAmount, false)} €/m"
                }
                drawKeyValueRow("  • ${g.name}", effortTag, if (eff.isOverdue) colorRed else colorMuted)
            }
        }
        cursorY += 8f
    }

    fun drawAdviceSection(s: MonthlyReportSnapshot, sectionNum: Int) {
        val note = if (s.alertCount == 0) "Situation maîtrisée" else "${s.alertCount} point${if (s.alertCount > 1) "s" else ""} d'attention"
        drawSectionHeader("$sectionNum. Points d'attention & Conseils", note)
        if (s.advices.isEmpty()) {
            drawKeyValueRow("Aucune alerte active", "OK", colorGreen)
        } else {
            s.advices.take(5).forEach { advice ->
                val col = if (advice.isPositiveHighlight) colorGreen else colorOrange
                drawKeyValueRow("• [${advice.badgeText}] ${advice.title}", advice.highlightAmountText, col)
            }
        }
        cursorY += 8f
    }

    fun drawRoutineSection(s: MonthlyReportSnapshot, sectionNum: Int) {
        drawSectionHeader("$sectionNum. Suivi de la routine (${s.activeMonthLabel})", "${s.validatedMonthsCount} mois validé${if (s.validatedMonthsCount > 1) "s" else ""}")
        s.routineSteps.forEach { step ->
            val mark = if (step.done) "[OK]" else "[  ]"
            drawKeyValueRow("$mark ${step.label}", step.detail, if (step.done) colorGreen else colorMuted)
        }
        cursorY += 10f
    }

    fun drawHistoryTrendsSection(s: MonthlyReportSnapshot, sectionNum: Int) {
        ensureSpace(155f)
        drawSectionHeader("$sectionNum. Tendances historiques (${s.historyRange.label})")

        val boxH = 118f
        if (s.enableSavings) {
            val boxGap = 12f
            val boxW = (CONTENT_W - boxGap) / 2f

            // Bloc gauche : Flux mensuels
            drawPdfFlowChart(
                rect = RectF(MARGIN, cursorY, MARGIN + boxW, cursorY + boxH),
                points = s.flowHistory
            )

            // Bloc droit : Patrimoine d'épargne
            drawPdfSavingsChart(
                rect = RectF(MARGIN + boxW + boxGap, cursorY, MARGIN + CONTENT_W, cursorY + boxH),
                points = s.savingsHistory
            )
        } else {
            drawPdfFlowChart(
                rect = RectF(MARGIN, cursorY, MARGIN + CONTENT_W, cursorY + boxH),
                points = s.flowHistory
            )
        }

        cursorY += boxH + 10f
    }

    private fun drawPdfFlowChart(rect: RectF, points: List<ReportMonthlyFlowPoint>) {
        fillPaint.color = colorSurface
        canvas.drawRoundRect(rect, 8f, 8f, fillPaint)
        canvas.drawRoundRect(rect, 8f, 8f, strokePaint)

        canvas.drawText("Flux mensuels (Rev. / Dép. / Solde)", rect.left + 10f, rect.top + 15f, boldPaint)
        if (points.size < 2) {
            canvas.drawText("Historique insuffisant (< 2 mois)", rect.left + 10f, rect.centerY(), mutedPaint)
            return
        }

        val cLeft = rect.left + 10f
        val cRight = rect.right - 10f
        val cTop = rect.top + 24f
        val cBottom = rect.bottom - 18f
        val cW = cRight - cLeft
        val cH = cBottom - cTop

        val maxBar = max(100.0, points.maxOf { max(it.income, it.expense) }) * 1.1
        val minVal = min(0.0, points.minOf { it.net }) * 1.1
        val span = max(1.0, maxBar - minVal)
        fun yFor(v: Double): Float = cTop + cH * (1f - ((v - minVal) / span).toFloat().coerceIn(0f, 1f))

        val zeroY = yFor(0.0)
        canvas.drawLine(cLeft, zeroY, cRight, zeroY, strokePaint)

        val slotW = cW / points.size
        val barW = (slotW * 0.28f).coerceIn(3f, 10f)
        val netPath = Path()
        val labelPaint = Paint(mutedPaint).apply { textSize = 7f; textAlign = Paint.Align.CENTER }
        val stepLbl = if (points.size <= 6) 1 else max(2, points.size / 4)

        points.forEachIndexed { idx, pt ->
            val cx = cLeft + slotW * idx + slotW / 2f
            fillPaint.color = colorGreen
            canvas.drawRect(cx - barW - 1f, yFor(pt.income), cx - 1f, zeroY, fillPaint)
            fillPaint.color = colorRed
            canvas.drawRect(cx + 1f, yFor(pt.expense), cx + 1f + barW, zeroY, fillPaint)

            val ny = yFor(pt.net)
            if (idx == 0) netPath.moveTo(cx, ny) else netPath.lineTo(cx, ny)
            if (idx == 0 || idx == points.lastIndex || idx % stepLbl == 0) {
                canvas.drawText(pt.shortLabel, cx, rect.bottom - 6f, labelPaint)
            }
        }

        val lineP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = colorPrimary
            strokeWidth = 1.6f
        }
        canvas.drawPath(netPath, lineP)
    }

    private fun drawPdfSavingsChart(rect: RectF, points: List<ReportSavingsPoint>) {
        fillPaint.color = colorSurface
        canvas.drawRoundRect(rect, 8f, 8f, fillPaint)
        canvas.drawRoundRect(rect, 8f, 8f, strokePaint)

        canvas.drawText("Patrimoine d'épargne", rect.left + 10f, rect.top + 15f, boldPaint)
        if (points.size < 2) {
            canvas.drawText("Historique insuffisant (< 2 mois)", rect.left + 10f, rect.centerY(), mutedPaint)
            return
        }

        val rightVal = Paint(boldPaint).apply { textAlign = Paint.Align.RIGHT; color = colorPrimary; textSize = 8.5f }
        canvas.drawText(formatAmount(points.last().totalSavings, false), rect.right - 10f, rect.top + 15f, rightVal)

        val cLeft = rect.left + 12f
        val cRight = rect.right - 12f
        val cTop = rect.top + 26f
        val cBottom = rect.bottom - 18f
        val cW = cRight - cLeft
        val cH = cBottom - cTop

        val minV = points.minOf { it.totalSavings }
        val maxV = points.maxOf { it.totalSavings }
        val pad = max(50.0, (maxV - minV) * 0.18)
        val sMin = max(0.0, minV - pad)
        val sMax = max(sMin + 100.0, maxV + pad * 0.6)
        val span = max(1.0, sMax - sMin)

        canvas.drawLine(cLeft, cBottom, cRight, cBottom, strokePaint)

        val stepX = cW / (points.size - 1).coerceAtLeast(1)
        val path = Path()
        val labelPaint = Paint(mutedPaint).apply { textSize = 7f; textAlign = Paint.Align.CENTER }
        val stepLbl = if (points.size <= 6) 1 else max(2, points.size / 4)

        points.forEachIndexed { idx, pt ->
            val x = cLeft + idx * stepX
            val y = cTop + cH * (1f - ((pt.totalSavings - sMin) / span).toFloat().coerceIn(0f, 1f))
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            if (idx == 0 || idx == points.lastIndex || idx % stepLbl == 0) {
                canvas.drawText(pt.shortLabel, x, rect.bottom - 6f, labelPaint)
            }
        }

        val lineP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = colorPrimary
            strokeWidth = 2f
        }
        canvas.drawPath(path, lineP)
    }

    private fun truncateText(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 3 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "…"
    }
}
