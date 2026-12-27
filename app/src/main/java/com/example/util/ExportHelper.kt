package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.local.SessionParticipantEntity
import com.example.data.local.SessionWithParticipants
import com.example.data.model.ParticipantStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ExportHelper {

    private const val PAGE_WIDTH = 612   // US Letter (8.5 in * 72)
    private const val PAGE_HEIGHT = 792  // US Letter (11 in * 72)
    private const val MARGIN = 36f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2

    // Column widths sum to 540 pt (= 612 - 72)
    private const val COL_NAME = 132f
    private const val COL_TRADE = 82f
    private const val COL_STATUS = 74f
    private const val COL_SCORE = 64f
    private const val COL_TIME = 76f
    private const val COL_SIG = 112f

    private const val FOOTER_AREA_HEIGHT = 82f
    private const val HEADER_BAND_HEIGHT = 84f

    suspend fun generateSessionPdf(
        localizedContext: Context,
        sessionWithParticipants: SessionWithParticipants,
        languageCode: String,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val exportDir = File(localizedContext.cacheDir, "exports").apply { mkdirs() }
            val session = sessionWithParticipants.session
            val safeDate = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US)
                .format(Date(session.createdAtMillis))
            val outFile = File(exportDir, "constancia_${session.id}_$safeDate.pdf")

            val participants = sessionWithParticipants.participants
            val pages = paginateParticipants(localizedContext, participants, session.courseWasDraft)

            val document = PdfDocument()
            try {
                val totalPages = pages.size.coerceAtLeast(1)

                pages.forEachIndexed { pageIndex, pageRows ->
                    val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex + 1).create()
                    val page = document.startPage(pageInfo)
                    drawSessionPage(
                        ctx = localizedContext,
                        canvas = page.canvas,
                        swp = sessionWithParticipants,
                        rows = pageRows,
                        pageNumber = pageIndex + 1,
                        totalPages = totalPages,
                        languageCode = languageCode,
                    )
                    document.finishPage(page)
                }

                FileOutputStream(outFile).use { stream ->
                    document.writeTo(stream)
                }
            } finally {
                runCatching { document.close() }
            }
            outFile
        }
    }

    internal fun measureRowHeight(
        ctx: Context,
        p: SessionParticipantEntity,
    ): Float {
        val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val tradePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 8.5f
        }
        val displayName = if (p.isLegacyGroup) {
            "${p.workerName}\n(${ctx.getString(R.string.legacy_group_label)})"
        } else {
            p.workerName
        }
        val nameLayout = StaticLayout.Builder
            .obtain(displayName, 0, displayName.length, namePaint, (COL_NAME - 10f).toInt())
            .build()
        val tradeText = buildString {
            append(p.workerTrade.ifBlank { "—" })
            val langTag = if (p.participantLanguage == "en") "EN" else "ES"
            append("\n").append(langTag)
        }
        val tradeLayout = StaticLayout.Builder
            .obtain(tradeText, 0, tradeText.length, tradePaint, (COL_TRADE - 8f).toInt())
            .build()
        val textH = maxOf(nameLayout.height, tradeLayout.height).toFloat() + 14f
        return maxOf(46f, textH)
    }

    internal fun tableStartY(wasDraft: Boolean): Float =
        HEADER_BAND_HEIGHT + 12f + 72f + 8f + (if (wasDraft) 26f else 0f) + 22f

    internal fun maxTableBottomY(): Float = PAGE_HEIGHT - FOOTER_AREA_HEIGHT - 12f

    internal fun paginateParticipants(
        ctx: Context,
        participants: List<SessionParticipantEntity>,
        wasDraft: Boolean,
    ): List<List<SessionParticipantEntity>> {
        if (participants.isEmpty()) return listOf(emptyList())
        val firstRowY = tableStartY(wasDraft)
        val maxY = maxTableBottomY()
        val availableHeight = maxY - firstRowY

        val pages = mutableListOf<List<SessionParticipantEntity>>()
        var current = mutableListOf<SessionParticipantEntity>()
        var usedHeight = 0f

        participants.forEach { p ->
            val h = measureRowHeight(ctx, p)
            if (current.isNotEmpty() && usedHeight + h > availableHeight) {
                pages.add(current)
                current = mutableListOf()
                usedHeight = 0f
            }
            current.add(p)
            usedHeight += h
        }
        if (current.isNotEmpty()) pages.add(current)
        return pages
    }

    private fun drawSessionPage(
        ctx: Context,
        canvas: Canvas,
        swp: SessionWithParticipants,
        rows: List<SessionParticipantEntity>,
        pageNumber: Int,
        totalPages: Int,
        languageCode: String,
    ) {
        val session = swp.session
        val navy = Color.parseColor("#12355B")
        val orange = Color.parseColor("#F28C28")
        val darkText = Color.parseColor("#102030")
        val mutedText = Color.parseColor("#3B4F64")
        val lightBox = Color.parseColor("#F2F5F9")
        val border = Color.parseColor("#C6D2DF")
        val greenBg = Color.parseColor("#DCFCE7")
        val greenText = Color.parseColor("#166534")
        val redBg = Color.parseColor("#FDE8E6")
        val redText = Color.parseColor("#9B1C1C")
        val slateBg = Color.parseColor("#E9EEF4")
        val amberBg = Color.parseColor("#FFF1DB")
        val amberText = Color.parseColor("#6A3500")

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(Color.WHITE)

        // Repeated header band on every page
        paint.color = navy
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), HEADER_BAND_HEIGHT - 6f, paint)
        paint.color = orange
        canvas.drawRect(0f, HEADER_BAND_HEIGHT - 6f, PAGE_WIDTH.toFloat(), HEADER_BAND_HEIGHT, paint)

        val headerTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 19f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DCE7F5")
            textSize = 10.5f
        }
        canvas.drawText(ctx.getString(R.string.legal_doc_title), MARGIN, 38f, headerTitlePaint)
        canvas.drawText(
            "${ctx.getString(R.string.app_name)}  •  ${ctx.getString(R.string.legal_doc_subtitle)}",
            MARGIN,
            58f,
            headerSubPaint,
        )
        val pageLabel = ctx.getString(R.string.pdf_page_counter, pageNumber, totalPages)
        val pageLabelWidth = headerSubPaint.measureText(pageLabel)
        canvas.drawText(pageLabel, PAGE_WIDTH - MARGIN - pageLabelWidth, 58f, headerSubPaint)

        var y = HEADER_BAND_HEIGHT + 12f

        // Metadata box repeated on every page
        val metaHeight = 72f
        val metaRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + metaHeight)
        paint.color = lightBox
        canvas.drawRoundRect(metaRect, 8f, 8f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f
        paint.color = border
        canvas.drawRoundRect(metaRect, 8f, 8f, paint)
        paint.style = Paint.Style.FILL

        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedText
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkText
            textSize = 9.5f
        }

        val leftColX = MARGIN + 10f
        val rightColX = MARGIN + CONTENT_WIDTH * 0.52f
        val colTextW = (CONTENT_WIDTH * 0.46f).toInt()

        canvas.drawText(ctx.getString(R.string.pdf_company_label), leftColX, y + 15f, labelPaint)
        drawSingleClipped(canvas, session.companyName.ifBlank { "—" }, valPaint, leftColX + 58f, y + 15f, colTextW - 58)

        canvas.drawText(ctx.getString(R.string.pdf_course_label), leftColX, y + 32f, labelPaint)
        val courseLabel = buildString {
            append(session.localizedCourseTitle(languageCode))
            if (session.courseVersion.isNotBlank()) append(" (v${session.courseVersion})")
        }
        drawSingleClipped(canvas, courseLabel, valPaint, leftColX + 58f, y + 32f, colTextW - 58)

        canvas.drawText(ctx.getString(R.string.pdf_date_label), leftColX, y + 49f, labelPaint)
        canvas.drawText(
            LocaleHelper.formatDateTime(session.createdAtMillis, languageCode),
            leftColX + 58f,
            y + 49f,
            valPaint,
        )

        canvas.drawText(ctx.getString(R.string.pdf_supervisor_label), rightColX, y + 15f, labelPaint)
        drawSingleClipped(canvas, session.supervisorName.ifBlank { "—" }, valPaint, rightColX + 66f, y + 15f, colTextW - 66)

        canvas.drawText(ctx.getString(R.string.pdf_jobsite_label), rightColX, y + 32f, labelPaint)
        drawSingleClipped(canvas, session.jobSite.ifBlank { "—" }, valPaint, rightColX + 66f, y + 32f, colTextW - 66)

        canvas.drawText(ctx.getString(R.string.pdf_talk_language_label), rightColX, y + 49f, labelPaint)
        val talkLangText = if (session.talkLanguage == "en") {
            ctx.getString(R.string.onboarding_lang_en)
        } else {
            ctx.getString(R.string.onboarding_lang_es)
        }
        canvas.drawText(talkLangText, rightColX + 66f, y + 49f, valPaint)

        if (session.isLegacyGroup) {
            val legacyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = amberText
                textSize = 8.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(ctx.getString(R.string.legacy_group_label), leftColX, y + 65f, legacyPaint)
        }

        y = metaRect.bottom + 8f

        // Show "Borrador" ONLY if courseWasDraft was true when talk was held
        if (session.courseWasDraft) {
            val draftRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 20f)
            paint.color = amberBg
            canvas.drawRoundRect(draftRect, 5f, 5f, paint)
            val draftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = amberText
                textSize = 8.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(ctx.getString(R.string.pdf_draft_notice), MARGIN + 10f, y + 13.5f, draftPaint)
            y += 26f
        }

        // Table Header
        val tableHeaderH = 22f
        paint.color = navy
        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + tableHeaderH, paint)

        val thPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        var x = MARGIN
        canvas.drawText(ctx.getString(R.string.pdf_col_name), x + 5f, y + 14.5f, thPaint); x += COL_NAME
        canvas.drawText(ctx.getString(R.string.pdf_col_trade), x + 4f, y + 14.5f, thPaint); x += COL_TRADE
        canvas.drawText(ctx.getString(R.string.pdf_col_status), x + 4f, y + 14.5f, thPaint); x += COL_STATUS
        canvas.drawText(ctx.getString(R.string.pdf_col_score), x + 4f, y + 14.5f, thPaint); x += COL_SCORE
        canvas.drawText(ctx.getString(R.string.pdf_col_time), x + 4f, y + 14.5f, thPaint); x += COL_TIME
        canvas.drawText(ctx.getString(R.string.pdf_col_signature), x + 4f, y + 14.5f, thPaint)
        y += tableHeaderH

        // Participant rows
        val cellNamePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkText
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkText
            textSize = 8.5f
        }

        rows.forEachIndexed { idx, p ->
            val rowH = measureRowHeight(ctx, p)
            if (idx % 2 == 1) {
                paint.color = Color.parseColor("#F8FAFC")
                canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + rowH, paint)
            }
            paint.style = Paint.Style.STROKE
            paint.color = border
            paint.strokeWidth = 0.7f
            canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + rowH, paint)
            paint.style = Paint.Style.FILL

            var cx = MARGIN
            // Vertical dividers
            val colWidths = listOf(COL_NAME, COL_TRADE, COL_STATUS, COL_SCORE, COL_TIME, COL_SIG)
            var divX = MARGIN
            colWidths.dropLast(1).forEach { w ->
                divX += w
                paint.color = border
                paint.strokeWidth = 0.5f
                canvas.drawLine(divX, y, divX, y + rowH, paint)
            }

            // Name
            val displayName = if (p.isLegacyGroup) {
                "${p.workerName}\n(${ctx.getString(R.string.legacy_group_label)})"
            } else {
                p.workerName
            }
            drawWrappedInBox(canvas, displayName, cellNamePaint, cx + 5f, y + 6f, (COL_NAME - 10f).toInt())
            cx += COL_NAME

            // Trade + individual talk language
            val langLabel = if (p.participantLanguage == "en") {
                ctx.getString(R.string.lang_short_en)
            } else {
                ctx.getString(R.string.lang_short_es)
            }
            val tradeAndLang = "${p.workerTrade.ifBlank { "—" }}\n$langLabel"
            drawWrappedInBox(canvas, tradeAndLang, cellPaint, cx + 4f, y + 7f, (COL_TRADE - 8f).toInt())
            cx += COL_TRADE

            // Status pill
            val (statusLabel, sBg, sFg) = when (p.participantStatus) {
                ParticipantStatus.PASSED -> Triple(ctx.getString(R.string.status_passed), greenBg, greenText)
                ParticipantStatus.FAILED -> Triple(ctx.getString(R.string.status_failed), redBg, redText)
                ParticipantStatus.ATTENDED_ONLY -> Triple(ctx.getString(R.string.status_attended_only), slateBg, darkText)
            }
            val pillRect = RectF(cx + 4f, y + 12f, cx + COL_STATUS - 4f, y + 32f)
            paint.color = sBg
            canvas.drawRoundRect(pillRect, 5f, 5f, paint)
            val statusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = sFg
                textSize = 7.8f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            while (statusPaint.textSize > 6.2f && statusPaint.measureText(statusLabel) > pillRect.width() - 4f) {
                statusPaint.textSize -= 0.4f
            }
            val sw = statusPaint.measureText(statusLabel)
            canvas.drawText(
                statusLabel,
                pillRect.left + (pillRect.width() - sw).coerceAtLeast(2f) / 2f,
                pillRect.top + 13f,
                statusPaint,
            )
            cx += COL_STATUS

            // Score
            val scoreText = if (p.participantStatus == ParticipantStatus.ATTENDED_ONLY || p.totalQuestions <= 0) {
                "—"
            } else {
                "${p.correctAnswers}/${p.totalQuestions}\n(${p.scorePercent}%)"
            }
            drawWrappedInBox(canvas, scoreText, cellPaint, cx + 4f, y + 10f, (COL_SCORE - 8f).toInt())
            cx += COL_SCORE

            // Time (12-hour format using phone timezone)
            val timeText = LocaleHelper.formatTime12hWithDate(p.signedAtMillis, languageCode)
            drawWrappedInBox(canvas, timeText, cellPaint, cx + 4f, y + 10f, (COL_TIME - 8f).toInt())
            cx += COL_TIME

            // Signature bitmap (aspect-ratio preserved)
            val sigFile = File(p.signaturePath)
            if (p.signaturePath.isNotBlank() && sigFile.exists()) {
                val bmp = BitmapFactory.decodeFile(sigFile.absolutePath)
                if (bmp != null) {
                    val pad = 4f
                    val boxW = COL_SIG - pad * 2
                    val boxH = rowH - pad * 2
                    val scale = minOf(boxW / bmp.width.toFloat(), boxH / bmp.height.toFloat())
                    val drawW = bmp.width * scale
                    val drawH = bmp.height * scale
                    val left = cx + pad + (boxW - drawW) / 2f
                    val top = y + pad + (boxH - drawH) / 2f
                    canvas.drawBitmap(
                        bmp,
                        Rect(0, 0, bmp.width, bmp.height),
                        RectF(left, top, left + drawW, top + drawH),
                        null,
                    )
                    bmp.recycle()
                }
            } else {
                canvas.drawText("—", cx + 10f, y + rowH / 2f, cellPaint)
            }

            y += rowH
        }

        // Repeated legal disclaimer footer on every page
        val footerTop = PAGE_HEIGHT - FOOTER_AREA_HEIGHT + 8f
        val disclaimerRect = RectF(MARGIN, footerTop, PAGE_WIDTH - MARGIN, footerTop + 42f)
        paint.color = lightBox
        canvas.drawRoundRect(disclaimerRect, 6f, 6f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.8f
        paint.color = border
        canvas.drawRoundRect(disclaimerRect, 6f, 6f, paint)
        paint.style = Paint.Style.FILL

        val discPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkText
            textSize = 9f
        }
        drawWrappedInBox(
            canvas = canvas,
            text = ctx.getString(R.string.legal_disclaimer),
            paint = discPaint,
            x = MARGIN + 10f,
            y = footerTop + 8f,
            width = (CONTENT_WIDTH - 20f).toInt(),
        )

        val footerInfoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedText
            textSize = 8.5f
        }
        canvas.drawText(
            "${ctx.getString(R.string.pdf_footer_generated)}  •  $pageLabel",
            MARGIN,
            PAGE_HEIGHT - 16f,
            footerInfoPaint,
        )
    }

    private fun drawWrappedInBox(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        width: Int,
    ) {
        if (width <= 4) return
        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(1.5f, 1.05f)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawSingleClipped(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        maxWidth: Int,
    ) {
        var display = text
        while (display.length > 3 && paint.measureText(display) > maxWidth) {
            display = display.dropLast(2) + "…"
        }
        canvas.drawText(display, x, y, paint)
    }

    suspend fun generateCsv(
        localizedContext: Context,
        sessions: List<SessionWithParticipants>,
        languageCode: String,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val exportDir = File(localizedContext.cacheDir, "exports").apply { mkdirs() }
            val safeDate = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            val outFile = File(exportDir, "registros_obra_segura_$safeDate.csv")
            val sb = StringBuilder()
            // UTF-8 BOM so Microsoft Excel displays Spanish accents correctly
            sb.append('\uFEFF')
            sb.appendLine(localizedContext.getString(R.string.csv_header))

            sessions.forEach { swp ->
                val s = swp.session
                val sessionDate = LocaleHelper.formatDateTime(s.createdAtMillis, languageCode)
                val courseTitle = s.localizedCourseTitle(languageCode)
                val draftStr = if (s.courseWasDraft) localizedContext.getString(R.string.csv_yes) else localizedContext.getString(R.string.csv_no)
                val legacyStr = if (s.isLegacyGroup) localizedContext.getString(R.string.legacy_group_label) else ""

                swp.participants.forEach { p ->
                    val statusLabel = when (p.participantStatus) {
                        ParticipantStatus.PASSED -> localizedContext.getString(R.string.status_passed)
                        ParticipantStatus.FAILED -> localizedContext.getString(R.string.status_failed)
                        ParticipantStatus.ATTENDED_ONLY -> localizedContext.getString(R.string.status_attended_only)
                    }
                    val signedTime = LocaleHelper.formatDateTime(p.signedAtMillis, languageCode)
                    val scoreCell = if (p.participantStatus == ParticipantStatus.ATTENDED_ONLY || p.totalQuestions <= 0) "" else "${p.scorePercent}%"
                    val row = listOf(
                        sessionDate,
                        s.companyName,
                        s.supervisorName,
                        s.jobSite,
                        p.participantLanguage.ifBlank { s.talkLanguage },
                        courseTitle,
                        s.courseVersion,
                        draftStr,
                        p.workerName,
                        p.workerTrade,
                        statusLabel,
                        if (p.participantStatus == ParticipantStatus.ATTENDED_ONLY) "" else p.correctAnswers.toString(),
                        if (p.participantStatus == ParticipantStatus.ATTENDED_ONLY) "" else p.totalQuestions.toString(),
                        scoreCell,
                        signedTime,
                        legacyStr,
                    ).joinToString(",") { TrainingLogic.sanitizeCsvCell(it) }
                    sb.appendLine(row)
                }
            }
            outFile.writeText(sb.toString(), Charsets.UTF_8)
            outFile
        }
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
