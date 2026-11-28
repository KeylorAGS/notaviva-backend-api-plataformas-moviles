package moviles.proyecto.notaviva_backend.studyai

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

/** Pruebas de agregación independientes de Gemini y PostgreSQL. */
class CoverageCalculatorTest {
    @Test fun `dos apuntes del mismo tema no duplican cobertura`() {
        assertEquals(50, CoverageCalculator.percentage(setOf(10L, 20L), listOf(10L, 10L)))
    }
    @Test fun `IDs ajenos no aumentan el porcentaje`() {
        assertEquals(50, CoverageCalculator.percentage(setOf(10L, 20L), listOf(10L, 999L)))
    }
    @Test fun `curso sin temas tiene cero cobertura`() {
        assertEquals(0, CoverageCalculator.percentage(emptySet(), listOf(10L)))
    }
}
