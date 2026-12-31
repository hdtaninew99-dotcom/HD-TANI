package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object ReportExporter {

    private fun reportsDir(context: Context): File =
        File(context.cacheDir, "reports").apply { if (!exists()) mkdirs() }

    private fun csvEscape(value: String): String {
        val clean = value.replace("\"", "\"\"").replace("\n", " ")
        return "\"$clean\""
    }

    fun exportExcelCsv(
        context: Context,
        title: String,
        records: List<Kehadiran>,
        leaves: List<PermintaanCuti>
    ): Result<File> = try {
        val fileName = "HD_TANI_Laporan_${WibTimeUtils.todayWibDate()}.csv"
        val file = File(reportsDir(context), fileName)
        val sb = StringBuilder()
        // UTF-8 BOM so Microsoft Excel opens Indonesian characters cleanly
        sb.append('\uFEFF')
        sb.append("HD TANI CORPORATION - $title\n")
        sb.append("Zona Waktu: Asia/Jakarta (WIB)\n\n")
        sb.append("No,Tanggal,Nama Karyawan,Jam Masuk,Jam Pulang,Durasi Kerja,Status,Alamat Lokasi Masuk,Indikasi GPS Palsu,Catatan Koreksi\n")
        records.forEachIndexed { idx, r ->
            sb.append(
                listOf(
                    (idx + 1).toString(),
                    csvEscape(r.dateWib),
                    csvEscape(r.employeeName),
                    csvEscape(r.clockInTime),
                    csvEscape(r.clockOutTime.ifBlank { "-" }),
                    csvEscape(WibTimeUtils.formatDuration(r.workDurationMinutes)),
                    csvEscape(AttendanceStatus.safeValueOf(r.clockInStatus).label),
                    csvEscape(r.clockInAddress),
                    csvEscape(if (r.clockInMockFlag || r.clockOutMockFlag) "YA (Periksa)" else "Tidak"),
                    csvEscape(r.correctionReason)
                ).joinToString(",")
            ).append("\n")
        }

        if (leaves.isNotEmpty()) {
            sb.append("\nREKAP IZIN, SAKIT & CUTI\n")
            sb.append("No,Nama Karyawan,Jenis,Mulai,Selesai,Status,Alasan,Catatan Admin\n")
            leaves.forEachIndexed { idx, l ->
                sb.append(
                    listOf(
                        (idx + 1).toString(),
                        csvEscape(l.employeeName),
                        csvEscape(LeaveType.safeValueOf(l.type).label),
                        csvEscape(l.startDate),
                        csvEscape(l.endDate),
                        csvEscape(LeaveStatus.safeValueOf(l.status).label),
                        csvEscape(l.reason),
                        csvEscape(l.adminNote)
                    ).joinToString(",")
                ).append("\n")
            }
        }

        file.writeText(sb.toString(), Charsets.UTF_8)
        Result.success(file)
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun exportPdf(
        context: Context,
        title: String,
        subtitle: String,
        records: List<Kehadiran>,
        leaves: List<PermintaanCuti>
    ): Result<File> = try {
        val fileName = "HD_TANI_Laporan_${WibTimeUtils.todayWibDate()}.pdf"
        val file = File(reportsDir(context), fileName)
        val doc = PdfDocument()

        val pageWidth = 842 // A4 Landscape points
        val pageHeight = 595
        val margin = 36f

        val headerPaint = Paint().apply {
            color = Color.parseColor("#144A28")
            style = Paint.Style.FILL
        }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        val subPaint = Paint().apply {
            color = Color.parseColor("#D8EEDB")
            textSize = 10f
            isAntiAlias = true
        }
        val textPaint = Paint().apply {
            color = Color.parseColor("#132218")
            textSize = 9.5f
            isAntiAlias = true
        }
        val boldPaint = Paint(textPaint).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            color = Color.parseColor("#144A28")
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#D0DDD3")
            strokeWidth = 1f
        }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas: Canvas = page.canvas

        fun drawPageHeader(c: Canvas) {
            c.drawRect(0f, 0f, pageWidth.toFloat(), 66f, headerPaint)
            c.drawText("HD TANI CORPORATION — $title", margin, 30f, titlePaint)
            c.drawText(
                "$subtitle • Dicetak: ${WibTimeUtils.formatTimestampWib(System.currentTimeMillis())}",
                margin, 49f, subPaint
            )
        }

        fun drawTableHeader(c: Canvas, y: Float) {
            c.drawText("No", margin, y, boldPaint)
            c.drawText("Tanggal", margin + 28f, y, boldPaint)
            c.drawText("Karyawan", margin + 100f, y, boldPaint)
            c.drawText("Masuk", margin + 250f, y, boldPaint)
            c.drawText("Pulang", margin + 305f, y, boldPaint)
            c.drawText("Durasi", margin + 360f, y, boldPaint)
            c.drawText("Status", margin + 415f, y, boldPaint)
            c.drawText("Lokasi", margin + 505f, y, boldPaint)
            c.drawLine(margin, y + 5f, pageWidth - margin, y + 5f, linePaint)
        }

        drawPageHeader(canvas)
        var y = 92f
        drawTableHeader(canvas, y)
        y += 20f

        records.forEachIndexed { idx, r ->
            if (y > pageHeight - 50f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                drawPageHeader(canvas)
                y = 92f
                drawTableHeader(canvas, y)
                y += 20f
            }
            canvas.drawText("${idx + 1}", margin, y, textPaint)
            canvas.drawText(r.dateWib, margin + 28f, y, textPaint)
            canvas.drawText(r.employeeName.take(26), margin + 100f, y, textPaint)
            canvas.drawText(r.clockInTime, margin + 250f, y, textPaint)
            canvas.drawText(r.clockOutTime.ifBlank { "-" }, margin + 305f, y, textPaint)
            canvas.drawText(WibTimeUtils.formatDuration(r.workDurationMinutes), margin + 360f, y, textPaint)
            canvas.drawText(AttendanceStatus.safeValueOf(r.clockInStatus).label, margin + 415f, y, textPaint)
            canvas.drawText(r.clockInAddress.take(46), margin + 505f, y, textPaint)
            canvas.drawLine(margin, y + 5f, pageWidth - margin, y + 5f, linePaint)
            y += 18f
        }

        if (records.isEmpty()) {
            canvas.drawText("Belum ada data kehadiran pada filter ini.", margin, y, textPaint)
            y += 22f
        }

        y += 12f
        val totalMinutes = records.sumOf { it.workDurationMinutes }
        canvas.drawText(
            "Ringkasan: Total ${records.size} catatan • Total jam kerja: ${WibTimeUtils.formatDuration(totalMinutes)} • Pengajuan izin/sakit/cuti: ${leaves.size}",
            margin, y, boldPaint
        )

        doc.finishPage(page)
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        Result.success(file)
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun shareFile(context: Context, file: File, mimeType: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Bagikan / Simpan Laporan"))
    }

    fun printPdfFile(context: Context, file: File) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(file.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out android.print.PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                try {
                    FileInputStream(file).use { input ->
                        FileOutputStream(destination?.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(android.print.PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.localizedMessage)
                }
            }
        }
        printManager.print(file.name, adapter, PrintAttributes.Builder().build())
    }
}
