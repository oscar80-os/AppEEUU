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
import com.example.data.local.TrainingRecordEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ExportHelper {

    private const val PAGE_WIDTH = 612  // US Letter width in points (8.5 x 72)
    private const val PAGE_HEIGHT = 792 // US Letter height in points (11 x 72)
    private const val MARGIN = 44f

    suspend fun generateRecordPdf(
        localizedContext: Context,
        record: TrainingRecordEntity,
        languageCode: String,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val exportDir = File(localizedContext.cacheDir, "exports").apply { mkdirs() }
            val safeDate = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US)
                .format(Date(record.completedAtMillis))
            val outFile = File(exportDir, "constancia_${record.id}_$safeDate.pdf")

            val document = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            drawCertificatePage(localizedContext, canvas, record, languageCode)

            document.finishPage(page)
            FileOutputStream(outFile).use { stream ->
                document.writeTo(stream)
            }
            document.close()
            outFile
        }
    }

    private fun drawCertificatePage(
        ctx: Context,
        canvas: Canvas,
        record: TrainingRecordEntity,
        languageCode: String,
    ) {
        val navy = Color.parseColor("#12355B")
        val orange = Color.parseColor("#F28C28")
        val darkText = Color.parseColor("#102030")
        val mutedText = Color.parseColor("#3B4F64")
        val lightBox = Color.parseColor("#F2F5F9")
        val border = Color.parseColor("#C6D2DF")
        val greenBg = Color.parseColor("#DCFCE7")
        val greenText = Color.parseColor("#166534")
        val amberBg = Color.parseColor("#FFF1DB")
        val amberText = Color.parseColor("#6A3500")

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(Color.WHITE)

        // Header band
        paint.color = navy
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 116f, paint)
        paint.color = orange
        canvas.drawRect(0f, 116f, PAGE_WIDTH.toFloat(), 124f, paint)

        val headerTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerSubtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DCE7F5")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        canvas.drawText(ctx.getString(R.string.legal_doc_title), MARGIN, 56f, headerTitlePaint)
        canvas.drawText(
            "${ctx.getString(R.string.app_name)}  •  ${ctx.getString(R.string.legal_doc_subtitle)}",
            MARGIN,
            82f,
            headerSubtitlePaint,
        )

        var y = 156f
        val contentWidth = (PAGE_WIDTH - MARGIN * 2).toInt()

        // Summary box
        val boxRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 132f)
        paint.color = lightBox
        canvas.drawRoundRect(boxRect, 12f, 12f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.2f
        paint.color = border
        canvas.drawRoundRect(boxRect, 12f, 12f, paint)
        paint.style = Paint.Style.FILL

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedText
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkText
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }

        val innerX = MARGIN + 18f
        val valX = MARGIN + 158f
        var rowY = y + 28f

        canvas.drawText(ctx.getString(R.string.pdf_company_label), innerX, rowY, labelPaint)
        canvas.drawText(record.companyName.ifBlank { "—" }, valX, rowY, valuePaint)

        rowY += 28f
        canvas.drawText(ctx.getString(R.string.pdf_course_label), innerX, rowY, labelPaint)
        canvas.drawText(record.localizedCourseTitle(languageCode), valX, rowY, valuePaint)

        rowY += 28f
        canvas.drawText(ctx.getString(R.string.pdf_date_label), innerX, rowY, labelPaint)
        canvas.drawText(
            LocaleHelper.formatDateTime(record.completedAtMillis, languageCode),
            valX,
            rowY,
            valuePaint,
        )

        rowY += 28f
        canvas.drawText(ctx.getString(R.string.pdf_score_label), innerX, rowY, labelPaint)
        val passedText = ctx.getString(
            R.string.pdf_passed_value,
            record.correctAnswers,
            record.totalQuestions,
            record.scorePercent,
        )
        val badgeRect = RectF(valX - 4f, rowY - 14f, valX + 200f, rowY + 6f)
        paint.color = greenBg
        canvas.drawRoundRect(badgeRect, 8f, 8f, paint)
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = greenText
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(passedText, valX + 6f, rowY, badgePaint)

        y = boxRect.bottom + 28f

        // Participants list
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navy
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(ctx.getString(R.string.pdf_participants_label), MARGIN, y, sectionPaint)
        y += 12f
        paint.color = border
        paint.strokeWidth = 1f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, paint)
        y += 20f

        val workers = record.workerNames()
        val workerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkText
            textSize = 12.5f
        }
        val maxWorkersShown = 10
        workers.take(maxWorkersShown).forEachIndexed { index, workerName ->
            canvas.drawText("${index + 1}. $workerName", MARGIN + 8f, y, workerPaint)
            y += 20f
        }
        if (workers.size > maxWorkersShown) {
            canvas.drawText("+${workers.size - maxWorkersShown} ...", MARGIN + 8f, y, labelPaint)
            y += 20f
        }

        y += 16f

        // Signature section
        canvas.drawText(ctx.getString(R.string.pdf_signature_label), MARGIN, y, sectionPaint)
        y += 12f
        val sigBox = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 118f)
        paint.color = Color.WHITE
        canvas.drawRoundRect(sigBox, 10f, 10f, paint)
        paint.style = Paint.Style.STROKE
        paint.color = border
        paint.strokeWidth = 1.2f
        canvas.drawRoundRect(sigBox, 10f, 10f, paint)
        paint.style = Paint.Style.FILL

        val sigFile = File(record.signaturePath)
        if (sigFile.exists()) {
            val bitmap = BitmapFactory.decodeFile(sigFile.absolutePath)
            if (bitmap != null) {
                val pad = 12f
                val availW = sigBox.width() - pad * 2
                val availH = sigBox.height() - pad * 2
                val scale = minOf(availW / bitmap.width.toFloat(), availH / bitmap.height.toFloat())
                val drawW = bitmap.width * scale
                val drawH = bitmap.height * scale
                val left = sigBox.left + (sigBox.width() - drawW) / 2f
                val top = sigBox.top + (sigBox.height() - drawH) / 2f
                canvas.drawBitmap(
                    bitmap,
                    Rect(0, 0, bitmap.width, bitmap.height),
                    RectF(left, top, left + drawW, top + drawH),
                    null,
                )
                bitmap.recycle()
            }
        }

        // Draft notice banner
        val footerTop = PAGE_HEIGHT - 134f
        val draftRect = RectF(MARGIN, footerTop, PAGE_WIDTH - MARGIN, footerTop + 34f)
        paint.color = amberBg
        canvas.drawRoundRect(draftRect, 8f, 8f, paint)
        val draftTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = amberText
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        drawWrappedText(
            canvas = canvas,
            text = ctx.getString(R.string.pdf_draft_notice),
            paint = draftTextPaint,
            x = MARGIN + 12f,
            y = footerTop + 10f,
            width = contentWidth - 24,
        )

        // Mandatory legal disclaimer box
        val disclaimerTop = footerTop + 44f
        val disclaimerRect = RectF(MARGIN, disclaimerTop, PAGE_WIDTH - MARGIN, disclaimerTop + 50f)
        paint.color = lightBox
        canvas.drawRoundRect(disclaimerRect, 8f, 8f, paint)
        val disclaimerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkText
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        drawWrappedText(
            canvas = canvas,
            text = ctx.getString(R.string.legal_disclaimer),
            paint = disclaimerPaint,
            x = MARGIN + 12f,
            y = disclaimerTop + 10f,
            width = contentWidth - 24,
        )

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedText
            textSize = 10f
        }
        canvas.drawText(
            ctx.getString(R.string.pdf_footer_generated),
            MARGIN,
            PAGE_HEIGHT - 22f,
            footerPaint,
        )
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        width: Int,
    ) {
        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2f, 1.1f)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    suspend fun generateCsv(
        localizedContext: Context,
        records: List<TrainingRecordEntity>,
        languageCode: String,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val exportDir = File(localizedContext.cacheDir, "exports").apply { mkdirs() }
            val safeDate = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            val outFile = File(exportDir, "registros_obra_segura_$safeDate.csv")
            val sb = StringBuilder()
            sb.appendLine(localizedContext.getString(R.string.csv_header))
            val passedStatus = localizedContext.getString(R.string.csv_status_passed)
            records.forEach { rec ->
                val date = LocaleHelper.formatDateTime(rec.completedAtMillis, languageCode)
                val course = rec.localizedCourseTitle(languageCode)
                val workers = rec.workerNames().joinToString("; ")
                sb.appendLine(
                    listOf(
                        date,
                        rec.companyName,
                        course,
                        workers,
                        rec.correctAnswers.toString(),
                        rec.totalQuestions.toString(),
                        "${rec.scorePercent}%",
                        passedStatus,
                    ).joinToString(",") { escapeCsv(it) },
                )
            }
            outFile.writeText(sb.toString(), Charsets.UTF_8)
            outFile
        }
    }

    private fun escapeCsv(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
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
