package com.example

import com.example.data.model.ResultRecord
import com.example.data.model.SystemSettings
import com.example.domain.GpaCalculator
import com.example.domain.ScientificCalculatorParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun scientificCalculator_evaluatesPrecedenceAndParentheses() {
        val result = ScientificCalculatorParser.evaluate("2 + 3 * (4 ^ 2 - 6)", isDegreeMode = true)
        assertTrue(result.isSuccess)
        assertEquals(32.0, result.getOrThrow(), 1e-9)
    }

    @Test
    fun scientificCalculator_evaluatesTrigDegreeAndRadianModes() {
        val sin30Deg = ScientificCalculatorParser.evaluate("sin(30)", isDegreeMode = true)
        assertEquals(0.5, sin30Deg.getOrThrow(), 1e-9)

        val cosPiRad = ScientificCalculatorParser.evaluate("cos(pi)", isDegreeMode = false)
        assertEquals(-1.0, cosPiRad.getOrThrow(), 1e-9)

        val asinHalf = ScientificCalculatorParser.evaluate("asin(0.5)", isDegreeMode = true)
        assertEquals(30.0, asinHalf.getOrThrow(), 1e-9)
    }

    @Test
    fun scientificCalculator_evaluatesLogsFactorialPercentAndGuardsDivZero() {
        assertEquals(2.0, ScientificCalculatorParser.evaluate("log(100)", true).getOrThrow(), 1e-9)
        assertEquals(1.0, ScientificCalculatorParser.evaluate("ln(e)", true).getOrThrow(), 1e-9)
        assertEquals(120.0, ScientificCalculatorParser.evaluate("5!", true).getOrThrow(), 1e-9)
        assertEquals(0.25, ScientificCalculatorParser.evaluate("25%", true).getOrThrow(), 1e-9)

        val divZero = ScientificCalculatorParser.evaluate("10 / (5 - 5)", true)
        assertTrue(divZero.isFailure)
    }

    @Test
    fun gpaCalculator_computesGradesGpaAndProjectionCorrectly() {
        val scale = SystemSettings.defaultGradingScale5()
        val gradeA = GpaCalculator.gradeFromScore(78.0, scale)
        assertEquals("A", gradeA.grade)
        assertEquals(5.0, gradeA.gradePoint, 1e-9)

        val gradeC = GpaCalculator.gradeFromScore(55.0, scale)
        assertEquals("C", gradeC.grade)
        assertEquals(3.0, gradeC.gradePoint, 1e-9)

        val records = listOf(
            ResultRecord(courseCode = "CSC101", creditUnit = 3, gradePoint = 5.0),
            ResultRecord(courseCode = "MTH101", creditUnit = 3, gradePoint = 3.0)
        )
        val summary = GpaCalculator.calculateGpa(records)
        assertEquals(6, summary.totalCredits)
        assertEquals(4.0, summary.gpa, 1e-9)

        val projected = GpaCalculator.projectPlannerGpa(
            existingCredits = 6,
            existingCgpa = 4.0,
            hypotheticalCourses = listOf(3 to 5.0, 3 to 5.0)
        )
        assertEquals(12, projected.totalCredits)
        assertEquals(4.5, projected.gpa, 1e-9)
    }
}
