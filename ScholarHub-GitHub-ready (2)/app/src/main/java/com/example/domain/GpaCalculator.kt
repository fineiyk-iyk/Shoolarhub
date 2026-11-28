package com.example.domain

import android.content.Context
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.example.data.model.GradeScaleEntry
import com.example.data.model.ResultRecord
import com.example.data.model.SystemSettings
import com.example.data.model.UserProfile
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

data class GpaSummary(
    val totalCredits: Int,
    val totalWeightedPoints: Double,
    val gpa: Double
)

object GpaCalculator {

    fun gradeFromScore(
        totalScore: Double,
        scale: List<GradeScaleEntry> = SystemSettings.defaultGradingScale5()
    ): GradeScaleEntry {
        val sorted = scale.sortedByDescending { it.minScore }
        return sorted.firstOrNull { totalScore >= it.minScore }
            ?: sorted.lastOrNull()
            ?: GradeScaleEntry("F", 0.0, 39.99, 0.0)
    }

    fun calculateGpa(records: List<ResultRecord>): GpaSummary {
        if (records.isEmpty()) return GpaSummary(0, 0.0, 0.0)
        var credits = 0
        var points = 0.0
        for (record in records) {
            credits += record.creditUnit
            points += record.gradePoint * record.creditUnit
        }
        val gpa = if (credits > 0) points / credits else 0.0
        return GpaSummary(credits, points, gpa)
    }

    fun projectPlannerGpa(
        existingCredits: Int,
        existingCgpa: Double,
        hypotheticalCourses: List<Pair<Int, Double>>
    ): GpaSummary {
        var credits = existingCredits
        var points = existingCredits * existingCgpa
        for ((unit, gp) in hypotheticalCourses) {
            if (unit > 0) {
                credits += unit
                points += unit * gp
            }
        }
        val projected = if (credits > 0) points / credits else 0.0
        return GpaSummary(credits, points, projected)
    }

    fun exportTranscriptPdf(
        context: Context,
        profile: UserProfile?,
        records: List<ResultRecord>,
        officialOnly: Boolean
    ): Result<File> = try {
        val filtered = if (officialOnly) {
            records.filter { it.recordSource == "OFFICIAL" && it.publicationStatus == "PUBLISHED" }
        } else {
            records
        }
        val pdf = PdfDocument()
        return try {
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            var page = pdf.startPage(pageInfo)
            var canvas = page.canvas

            val titlePaint = Paint().apply {
                textSize = 18f
                isFakeBoldText = true
                color = android.graphics.Color.rgb(11, 27, 54)
            }
            val headerPaint = Paint().apply {
                textSize = 12f
                isFakeBoldText = true
                color = android.graphics.Color.rgb(21, 50, 94)
            }
            val bodyPaint = Paint().apply {
                textSize = 10.5f
                color = android.graphics.Color.DKGRAY
            }
            val goldPaint = Paint().apply {
                color = android.graphics.Color.rgb(197, 155, 39)
                strokeWidth = 2f
            }

            var y = 48f
            canvas.drawText("SCHOLARHUB ACADEMIC RECORD", 40f, y, titlePaint)
            y += 14f
            canvas.drawLine(40f, y, 555f, y, goldPaint)
            y += 22f

            canvas.drawText("Student: ${profile?.fullName ?: "Student"}", 40f, y, headerPaint)
            canvas.drawText("Matric No: ${profile?.matricNumber?.ifBlank { "N/A" } ?: "N/A"}", 340f, y, bodyPaint)
            y += 16f
            canvas.drawText("Programme: ${profile?.programme?.ifBlank { "N/A" } ?: "N/A"}", 40f, y, bodyPaint)
            canvas.drawText("Level: ${profile?.level ?: "N/A"}", 340f, y, bodyPaint)
            y += 16f
            canvas.drawText(
                "Record Mode: ${if (officialOnly) "Official Published Results" else "Combined (Official + Personal Estimates)"}",
                40f,
                y,
                bodyPaint
            )
            y += 24f

            canvas.drawText("Code", 40f, y, headerPaint)
            canvas.drawText("Course Title", 110f, y, headerPaint)
            canvas.drawText("Unit", 320f, y, headerPaint)
            canvas.drawText("Score", 365f, y, headerPaint)
            canvas.drawText("Grade", 415f, y, headerPaint)
            canvas.drawText("Source", 465f, y, headerPaint)
            y += 8f
            canvas.drawLine(40f, y, 555f, y, goldPaint)
            y += 16f

            for (item in filtered) {
                if (y > 780f) {
                    pdf.finishPage(page)
                    page = pdf.startPage(pageInfo)
                    canvas = page.canvas
                    y = 48f
                }
                val title = if (item.courseTitle.length > 32) item.courseTitle.take(29) + "..." else item.courseTitle
                val sourceTag = if (item.recordSource == "OFFICIAL") "Official" else "Estimate"
                canvas.drawText(item.courseCode, 40f, y, bodyPaint)
                canvas.drawText(title, 110f, y, bodyPaint)
                canvas.drawText(item.creditUnit.toString(), 325f, y, bodyPaint)
                canvas.drawText(String.format(Locale.US, "%.1f", item.totalScore), 365f, y, bodyPaint)
                canvas.drawText(item.grade, 422f, y, bodyPaint)
                canvas.drawText(sourceTag, 465f, y, bodyPaint)
                y += 16f
            }

            val summary = calculateGpa(filtered)
            y += 16f
            canvas.drawLine(40f, y, 555f, y, goldPaint)
            y += 20f
            canvas.drawText(
                "Total Credits: ${summary.totalCredits}    |    Cumulative GPA: ${String.format(Locale.US, "%.2f", summary.gpa)}",
                40f,
                y,
                titlePaint
            )

            pdf.finishPage(page)
            val outFile = File(context.cacheDir, "scholarhub_transcript_${System.currentTimeMillis()}.pdf")
            FileOutputStream(outFile).use { pdf.writeTo(it) }
            Result.success(outFile)
        } finally {
            pdf.close()
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}
