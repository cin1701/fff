package com.example.congluong.platform

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.congluong.domain.calendar.LunarCalendar
import com.example.congluong.domain.model.DateKey
import com.example.congluong.domain.model.DayRecord
import com.example.congluong.domain.model.HolidayItem
import com.example.congluong.domain.model.MonthKey
import com.example.congluong.domain.model.PayslipGroup
import com.example.congluong.domain.model.PayslipResult
import com.example.congluong.domain.model.PayslipViewMode
import com.example.congluong.domain.model.ShiftType
import com.example.congluong.domain.payroll.Formatters
import com.example.congluong.domain.payroll.PayslipTableModel
import com.example.congluong.domain.payroll.PayslipTableMoneyRow
import java.io.File
import java.io.FileOutputStream

object ExportService {
  private fun exportsDir(context: Context): File =
    File(context.cacheDir, "exports").apply { mkdirs() }

  private fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String, subject: String? = null) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent =
      Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        if (!subject.isNullOrBlank()) {
          putExtra(Intent.EXTRA_SUBJECT, subject)
        }
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    val chooser = Intent.createChooser(intent, chooserTitle).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(chooser)
  }

  fun shareJsonBackup(context: Context, jsonContent: String, timestampTag: String) {
    val file = File(exportsDir(context), "CongLuong_Backup_$timestampTag.json")
    file.writeText(jsonContent, Charsets.UTF_8)
    shareFile(
      context = context,
      file = file,
      mimeType = "application/json",
      chooserTitle = "Gửi sao lưu JSON (Gmail / Drive / Lưu tệp)",
      subject = "Sao lưu dữ liệu CôngLương ($timestampTag)",
    )
  }

  fun shareCsvTimesheet(
    context: Context,
    monthKey: MonthKey,
    cycleDates: List<DateKey>,
    attendanceMap: Map<String, DayRecord>,
    holidayMap: Map<DateKey, HolidayItem>,
  ) {
    val sb = StringBuilder()
    sb.append('\uFEFF') // UTF-8 BOM for Vietnamese Excel compatibility
    sb.appendLine("Ngày,Thứ,Âm lịch,Ngày lễ,Ca làm,Ngày công,Tăng ca (h),Chủ nhật (h),Làm lễ (h),Mã phép,Ghi chú")
    for (date in cycleDates) {
      val rec = attendanceMap[date.toIsoString()]
      val lunar = LunarCalendar.convertSolarToLunar(date)
      val holiday = holidayMap[date]?.name ?: ""
      val shiftLabel = if (rec?.shift == ShiftType.NIGHT) "Ca đêm" else "Ca ngày"
      val units = rec?.workUnits ?: 0.0
      val ot = rec?.otHours ?: 0.0
      val sun = rec?.sundayHours ?: 0.0
      val hol = rec?.holidayHours ?: 0.0
      val leave = rec?.leaveCode ?: ""
      val note = (rec?.note ?: "").replace("\"", "\"\"")
      sb.appendLine(
        "${date.toIsoString()},${Formatters.shortWeekdayVi(date)},${lunar.day}/${lunar.month},\"$holiday\",$shiftLabel,$units,$ot,$sun,$hol,$leave,\"$note\""
      )
    }
    val file = File(exportsDir(context), "BangCong_${monthKey.toIsoString()}.csv")
    file.writeText(sb.toString(), Charsets.UTF_8)
    shareFile(
      context = context,
      file = file,
      mimeType = "text/csv",
      chooserTitle = "Xuất bảng công CSV (${monthKey.displayLabel()})",
      subject = "Bảng chấm công ${monthKey.displayLabel()}",
    )
  }

  fun sharePayslipPdf(
    context: Context,
    payslip: PayslipResult,
    viewMode: PayslipViewMode = PayslipViewMode.CARD,
    tableModel: PayslipTableModel? = null,
  ) {
    val suffix = if (viewMode == PayslipViewMode.TABLE) "_Bang" else ""
    val file = File(exportsDir(context), "PhieuLuong_${payslip.monthKey.toIsoString()}$suffix.pdf")
    val doc = PdfDocument()
    val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
    val page = doc.startPage(pageInfo)
    if (viewMode == PayslipViewMode.TABLE && tableModel != null) {
      drawPayslipTableFittedToPage(page.canvas, 595f, 842f, payslip, tableModel)
    } else {
      drawPayslipOnCanvas(page.canvas, 595f, 842f, payslip)
    }
    doc.finishPage(page)
    FileOutputStream(file).use { out -> doc.writeTo(out) }
    doc.close()

    shareFile(
      context = context,
      file = file,
      mimeType = "application/pdf",
      chooserTitle = "Chia sẻ Phiếu lương PDF (${payslip.monthKey.displayLabel()})",
      subject = "Phiếu lương ${payslip.monthKey.displayLabel()}",
    )
  }

  fun sharePayslipPng(
    context: Context,
    payslip: PayslipResult,
    viewMode: PayslipViewMode = PayslipViewMode.CARD,
    tableModel: PayslipTableModel? = null,
  ) {
    val width = 1080
    val scale = width / 595f
    val logicalHeight =
      if (viewMode == PayslipViewMode.TABLE && tableModel != null) {
        measurePayslipTableHeight(tableModel).coerceAtLeast(620f)
      } else {
        1720f / scale
      }
    val height = (logicalHeight * scale).toInt().coerceIn(800, 4096)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(Color.WHITE)
    canvas.save()
    canvas.scale(scale, scale)
    if (viewMode == PayslipViewMode.TABLE && tableModel != null) {
      drawPayslipTableOnCanvas(canvas, 595f, payslip, tableModel)
    } else {
      drawPayslipOnCanvas(canvas, 595f, height / scale, payslip)
    }
    canvas.restore()

    val suffix = if (viewMode == PayslipViewMode.TABLE) "_Bang" else ""
    val file = File(exportsDir(context), "PhieuLuong_${payslip.monthKey.toIsoString()}$suffix.png")
    FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
    bitmap.recycle()

    shareFile(
      context = context,
      file = file,
      mimeType = "image/png",
      chooserTitle = "Chia sẻ Ảnh Phiếu lương (${payslip.monthKey.displayLabel()})",
      subject = "Ảnh Phiếu lương ${payslip.monthKey.displayLabel()}",
    )
  }

  fun printPayslip(
    context: Context,
    payslip: PayslipResult,
    viewMode: PayslipViewMode = PayslipViewMode.CARD,
    tableModel: PayslipTableModel? = null,
  ) {
    val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
    val jobName = "PhieuLuong_${payslip.monthKey.toIsoString()}"
    printManager.print(
      jobName,
      object : PrintDocumentAdapter() {
        override fun onLayout(
          oldAttributes: PrintAttributes?,
          newAttributes: PrintAttributes,
          cancellationSignal: CancellationSignal?,
          callback: LayoutResultCallback,
          extras: Bundle?,
        ) {
          if (cancellationSignal?.isCanceled == true) {
            callback.onLayoutCancelled()
            return
          }
          val info =
            PrintDocumentInfo.Builder("$jobName.pdf")
              .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
              .setPageCount(1)
              .build()
          callback.onLayoutFinished(info, true)
        }

        override fun onWrite(
          pages: Array<out PageRange>?,
          destination: ParcelFileDescriptor,
          cancellationSignal: CancellationSignal?,
          callback: WriteResultCallback,
        ) {
          val doc = PdfDocument()
          val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
          val page = doc.startPage(pageInfo)
          if (viewMode == PayslipViewMode.TABLE && tableModel != null) {
            drawPayslipTableFittedToPage(page.canvas, 595f, 842f, payslip, tableModel)
          } else {
            drawPayslipOnCanvas(page.canvas, 595f, 842f, payslip)
          }
          doc.finishPage(page)
          try {
            FileOutputStream(destination.fileDescriptor).use { out -> doc.writeTo(out) }
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
          } catch (e: Exception) {
            callback.onWriteFailed(e.message)
          } finally {
            doc.close()
          }
        }
      },
      null,
    )
  }

  private fun drawPayslipOnCanvas(canvas: Canvas, width: Float, height: Float, payslip: PayslipResult) {
    canvas.drawColor(Color.WHITE)
    val margin = 36f
    var y = 44f

    val titlePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(15, 23, 42)
        textSize = 18f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    val subPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(71, 85, 105)
        textSize = 10.5f
      }
    val sectionPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(37, 99, 235)
        textSize = 11.5f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    val itemPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(30, 41, 59)
        textSize = 10.5f
      }
    val amountPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(15, 23, 42)
        textSize = 10.5f
        textAlign = Paint.Align.RIGHT
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
      }
    val linePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(226, 232, 240)
        strokeWidth = 1f
      }

    // Header banner
    canvas.drawText("PHIẾU LƯƠNG CÁ NHÂN — ${payslip.monthKey.displayLabel().uppercase()}", margin, y, titlePaint)
    y += 18f
    val rateLine =
      if (payslip.otHourlyRate > payslip.hourlyRate) {
        "Công chuẩn: ${payslip.standardWorkDays} ngày · Lương giờ: ${Formatters.formatVnd(payslip.hourlyRate.toLong())} · Tăng ca: ${Formatters.formatVnd(payslip.otHourlyRate.toLong())}/h"
      } else {
        "Công chuẩn: ${payslip.standardWorkDays} ngày · Đơn giá giờ: ${Formatters.formatVnd(payslip.hourlyRate.toLong())}"
      }
    canvas.drawText(rateLine, margin, y, subPaint)
    y += 12f
    canvas.drawLine(margin, y, width - margin, y, linePaint)
    y += 20f

    val groupTitles =
      listOf(
        PayslipGroup.BASE_AND_ALLOWANCE to "1. MỨC LƯƠNG & PHỤ CẤP",
        PayslipGroup.OVERTIME_AND_NIGHT to "2. TĂNG CA & CA ĐÊM (8 MỨC %)",
        PayslipGroup.OTHER_EARNINGS to "3. KHOẢN CỘNG KHÁC",
        PayslipGroup.DEDUCTIONS to "4. KHẤU TRỪ & THUẾ TNCN",
      )

    for ((group, header) in groupTitles) {
      val items = payslip.lines.filter { it.group == group }
      canvas.drawText(header, margin, y, sectionPaint)
      y += 14f
      for (item in items) {
        val label =
          if (item.computedQuantity > 0.0 && item.group == PayslipGroup.OVERTIME_AND_NIGHT) {
            "${item.title} (${Formatters.formatHoursAlways(item.computedQuantity)} ${item.quantityUnit})"
          } else {
            item.title
          }
        val tag = if (item.isOverridden) " [Sửa tay]" else ""
        canvas.drawText(label + tag, margin + 6f, y, itemPaint)
        val amtText =
          if (item.isDeduction && item.finalAmount > 0L) {
            "-${Formatters.formatVnd(item.finalAmount)}"
          } else {
            Formatters.formatVnd(item.finalAmount)
          }
        canvas.drawText(amtText, width - margin, y, amountPaint)
        y += 16f
      }
      y += 6f
      canvas.drawLine(margin, y, width - margin, y, linePaint)
      y += 16f
    }

    // Summary box
    val boxPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(239, 246, 255)
      }
    canvas.drawRoundRect(margin, y, width - margin, y + 78f, 10f, 10f, boxPaint)
    y += 22f
    canvas.drawText("Tổng thu nhập (Gross)", margin + 14f, y, itemPaint)
    canvas.drawText(Formatters.formatVnd(payslip.grossIncome), width - margin - 14f, y, amountPaint)
    y += 18f
    canvas.drawText("Tổng khấu trừ", margin + 14f, y, itemPaint)
    canvas.drawText("-${Formatters.formatVnd(payslip.totalDeductions)}", width - margin - 14f, y, amountPaint)
    y += 22f
    val netTitle =
      Paint(titlePaint).apply {
        color = Color.rgb(29, 78, 216)
        textSize = 14f
      }
    val netAmt =
      Paint(amountPaint).apply {
        color = Color.rgb(29, 78, 216)
        textSize = 14f
      }
    canvas.drawText("THỰC LÃNH", margin + 14f, y, netTitle)
    canvas.drawText(Formatters.formatVnd(payslip.netPay), width - margin - 14f, y, netAmt)
  }

  private fun measurePayslipTableHeight(table: PayslipTableModel): Float {
    val headerArea = 82f
    val rowH = 26f
    val secH = 26f
    val netH = 34f
    val noteH = 18f
    val refH = if (table.employerInsuranceAmount > 0L) 18f else 0f
    val footerPad = 36f
    val countRows =
      table.summaryRows.size +
        table.salaryRows.size +
        table.otherRows.size +
        table.deductionRows.size +
        2 // TỔNG LƯƠNG + TỔNG THU NHẬP
    val countHeaders = if (table.otherRows.isNotEmpty()) 2 else 1
    return headerArea + (countRows * rowH) + (countHeaders * secH) + netH + noteH + refH + footerPad
  }

  private fun drawPayslipTableFittedToPage(
    canvas: Canvas,
    pageWidth: Float,
    pageHeight: Float,
    payslip: PayslipResult,
    table: PayslipTableModel,
  ) {
    canvas.drawColor(Color.WHITE)
    val neededHeight = measurePayslipTableHeight(table)
    if (neededHeight > pageHeight) {
      val fitScale = (pageHeight - 20f) / neededHeight
      canvas.save()
      val tx = (pageWidth - pageWidth * fitScale) / 2f
      canvas.translate(tx, 10f)
      canvas.scale(fitScale, fitScale)
      drawPayslipTableOnCanvas(canvas, pageWidth, payslip, table)
      canvas.restore()
    } else {
      drawPayslipTableOnCanvas(canvas, pageWidth, payslip, table)
    }
  }

  private fun drawPayslipTableOnCanvas(
    canvas: Canvas,
    width: Float,
    payslip: PayslipResult,
    table: PayslipTableModel,
  ) {
    canvas.drawColor(Color.WHITE)
    val margin = 30f
    val tableLeft = margin
    val tableRight = width - margin
    val tableWidth = tableRight - tableLeft
    val divider1X = tableLeft + tableWidth * 0.48f
    val divider2X = tableLeft + tableWidth * 0.74f
    val rowH = 26f
    val secH = 26f
    val netH = 34f
    val fullColHeader = "ĐỦ ${table.standardWorkDays} CÔNG"

    val borderPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(71, 85, 105)
        strokeWidth = 1f
        style = Paint.Style.STROKE
      }
    val outerBorderPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(30, 41, 59)
        strokeWidth = 1.4f
        style = Paint.Style.STROKE
      }
    val headerBgPaint = Paint().apply { color = Color.rgb(241, 245, 249) }
    val yellowBgPaint = Paint().apply { color = Color.rgb(253, 224, 71) }

    val titlePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(15, 23, 42)
        textSize = 16.5f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    val subPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(71, 85, 105)
        textSize = 10f
      }
    val headerTextPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(15, 23, 42)
        textSize = 10.5f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    val headerAccentPaint =
      Paint(headerTextPaint).apply {
        color = Color.rgb(15, 118, 110)
      }
    val cellLabelPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(15, 23, 42)
        textSize = 10.5f
      }
    val cellBoldLabelPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(15, 23, 42)
        textSize = 11f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    val cellValueCenterPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(15, 23, 42)
        textSize = 10.5f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    val cellFullAmountPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(71, 85, 105)
        textSize = 10.5f
        textAlign = Paint.Align.RIGHT
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
      }
    val cellAmountPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(15, 23, 42)
        textSize = 10.5f
        textAlign = Paint.Align.RIGHT
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
      }
    val cellBoldFullPaint =
      Paint(cellAmountPaint).apply {
        color = Color.rgb(15, 118, 110)
        textSize = 11f
      }
    val cellBoldAmountPaint =
      Paint(cellAmountPaint).apply {
        textSize = 11f
      }
    val netLabelPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(15, 23, 42)
        textSize = 12.5f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    val netFullAmountPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(30, 41, 59)
        textSize = 12f
        textAlign = Paint.Align.RIGHT
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
      }
    val netAmountPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(15, 23, 42)
        textSize = 12.5f
        textAlign = Paint.Align.RIGHT
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
      }

    var y = 40f
    canvas.drawText("BẢNG PHIẾU LƯƠNG — ${payslip.monthKey.displayLabel().uppercase()}", margin, y, titlePaint)
    y += 16f
    val subtitle =
      "Công chuẩn: ${table.standardWorkDays} ngày · Lương giờ: ${Formatters.formatVnd(payslip.hourlyRate.toLong())}" +
        if (payslip.otHourlyRate > payslip.hourlyRate) " · OT: ${Formatters.formatVnd(payslip.otHourlyRate.toLong())}/h" else ""
    canvas.drawText(subtitle, margin, y, subPaint)
    y += 16f

    val tableTop = y
    var moneyStartY = y

    fun drawRowDivider() {
      canvas.drawLine(tableLeft, y, tableRight, y, borderPaint)
    }

    fun textBaseline(top: Float, h: Float, paint: Paint): Float =
      top + h / 2f - (paint.descent() + paint.ascent()) / 2f

    fun drawSectionHeader(left: String, mid: String, right: String) {
      canvas.drawRect(tableLeft, y, tableRight, y + secH, headerBgPaint)
      val base = textBaseline(y, secH, headerTextPaint)
      canvas.drawText(left, (tableLeft + divider1X) / 2f, base, headerTextPaint)
      canvas.drawText(mid, (divider1X + divider2X) / 2f, base, headerAccentPaint)
      canvas.drawText(right, (divider2X + tableRight) / 2f, base, headerTextPaint)
      y += secH
      drawRowDivider()
    }

    fun drawMoneyRow(row: PayslipTableMoneyRow) {
      val base = textBaseline(y, rowH, cellLabelPaint)
      val suffix = if (row.isOverridden) " [Sửa]" else ""
      canvas.drawText(row.label + suffix, tableLeft + 8f, base, cellLabelPaint)
      val fullText =
        if (row.fullAmount == null || row.fullAmount == 0L) "-"
        else Formatters.formatNumber(row.fullAmount)
      val amtText = if (row.amount == 0L) "-" else Formatters.formatNumber(row.amount)
      canvas.drawText(fullText, divider2X - 8f, base, cellFullAmountPaint)
      canvas.drawText(amtText, tableRight - 8f, base, cellAmountPaint)
      y += rowH
      drawRowDivider()
    }

    fun drawSubtotalRow(label: String, fullAmount: Long, actualAmount: Long) {
      canvas.drawRect(tableLeft, y, tableRight, y + rowH, headerBgPaint)
      val base = textBaseline(y, rowH, cellBoldLabelPaint)
      canvas.drawText(label, tableLeft + 8f, base, cellBoldLabelPaint)
      canvas.drawText(Formatters.formatNumber(fullAmount), divider2X - 8f, base, cellBoldFullPaint)
      canvas.drawText(Formatters.formatNumber(actualAmount), tableRight - 8f, base, cellBoldAmountPaint)
      y += rowH
      drawRowDivider()
    }

    // 1. Summary rows (2 columns spanning full+actual area)
    for (row in table.summaryRows) {
      val base = textBaseline(y, rowH, cellLabelPaint)
      canvas.drawText(row.label, tableLeft + 8f, base, cellLabelPaint)
      canvas.drawText(row.value, (divider1X + tableRight) / 2f, base, cellValueCenterPaint)
      y += rowH
      drawRowDivider()
    }

    moneyStartY = y

    // 2. MỨC LƯƠNG
    drawSectionHeader("MỨC LƯƠNG", fullColHeader, "THÀNH TIỀN")
    for (row in table.salaryRows) drawMoneyRow(row)
    drawSubtotalRow("TỔNG LƯƠNG", table.fullTotalSalaryBase, table.totalSalaryBase)

    // 3. KHOẢN KHÁC
    if (table.otherRows.isNotEmpty()) {
      drawSectionHeader("KHOẢN KHÁC", fullColHeader, "THÀNH TIỀN")
      for (row in table.otherRows) drawMoneyRow(row)
    }
    drawSubtotalRow("TỔNG THU NHẬP", table.fullGrossIncome, table.grossIncome)

    // 4. Deductions
    for (row in table.deductionRows) drawMoneyRow(row)

    // 5. THỰC LÃNH (bright yellow highlight row)
    canvas.drawRect(tableLeft, y, tableRight, y + netH, yellowBgPaint)
    val netBase = textBaseline(y, netH, netLabelPaint)
    canvas.drawText("THỰC LÃNH", tableLeft + 8f, netBase, netLabelPaint)
    canvas.drawText(Formatters.formatNumber(table.fullNetPay), divider2X - 8f, netBase, netFullAmountPaint)
    canvas.drawText(Formatters.formatNumber(table.netPay), tableRight - 8f, netBase, netAmountPaint)
    y += netH

    // Vertical column separators & outer frame
    canvas.drawLine(divider1X, tableTop, divider1X, y, borderPaint)
    canvas.drawLine(divider2X, moneyStartY, divider2X, y, borderPaint)
    canvas.drawRect(tableLeft, tableTop, tableRight, y, outerBorderPaint)

    y += 16f
    val notePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(71, 85, 105)
        textSize = 9.5f
      }
    canvas.drawText(
      "Cột \"$fullColHeader\" tính lương đủ tháng chuẩn (chưa gồm tăng ca / thưởng đột xuất).",
      tableLeft,
      y,
      notePaint,
    )

    if (table.employerInsuranceAmount > 0L) {
      y += 16f
      val refPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.rgb(4, 120, 87)
          textSize = 9.5f
        }
      canvas.drawText(
        "Tham khảo: Công ty đóng BH (21,5%) ≈ ${Formatters.formatVnd(table.employerInsuranceAmount)} (không trừ vào thực lãnh).",
        tableLeft,
        y,
        refPaint,
      )
    }
  }
}
