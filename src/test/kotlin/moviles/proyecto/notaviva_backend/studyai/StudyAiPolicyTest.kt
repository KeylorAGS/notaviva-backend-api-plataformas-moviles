package moviles.proyecto.notaviva_backend.studyai

import org.junit.jupiter.api.Test
import tools.jackson.databind.json.JsonMapper
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Pruebas locales de la validación de respuestas de IA; sin PostgreSQL, clave ni consumo de Gemini. */
class StudyAiPolicyTest {
    private val json = JsonMapper.builder().build()
    private val topics = listOf(TopicSnapshot(10, "JWT"), TopicSnapshot(20, "OAuth"))

    /** La cobertura la calcula el servidor; el porcentaje de la IA se ignora. */
    @Test
    fun `calcula cobertura y faltantes sin aceptar porcentajes de la IA`() {
        val root = json.readTree("""
            {"pages":[{"number":1,"text":"JWT permite transportar claims firmados."}],
             "coveredTopics":[{"topicId":10,"evidence":"JWT permite transportar claims firmados."}],
             "coveragePercent":100}
        """.trimIndent())
        val result = StudyAiPolicy.parseAnalysis(root, topics, 1)
        assertEquals(50, result.coveragePercent)
        assertEquals(listOf(20L), result.missingTopicIds)
    }

    /** Un ID inventado se descarta; ya no tumba todo el análisis. */
    @Test
    fun `descarta IDs inventados por el proveedor`() {
        val root = json.readTree("""
            {"pages":[{"number":1,"text":"JWT permite transportar claims firmados."}],
             "coveredTopics":[{"topicId":999,"evidence":"JWT permite transportar claims firmados."}]}
        """.trimIndent())
        val result = StudyAiPolicy.parseAnalysis(root, topics, 1)
        assertTrue(result.coveredTopics.isEmpty())
        assertEquals(listOf(10L, 20L), result.missingTopicIds)
    }

    /** Evidencia que no está en la transcripción no cuenta como cobertura. */
    @Test
    fun `descarta evidencia que no aparece en la transcripcion`() {
        val root = json.readTree("""
            {"pages":[{"number":1,"text":"Apuntes generales del curso."}],
             "coveredTopics":[{"topicId":10,"evidence":"JWT utiliza una firma digital."}]}
        """.trimIndent())
        assertEquals(0, StudyAiPolicy.parseAnalysis(root, topics, 1).coveragePercent)
    }

    /** Tildes, mayúsculas y puntuación distintas no invalidan una evidencia real. */
    @Test
    fun `acepta evidencia con diferencias de tildes y puntuacion`() {
        val root = json.readTree("""
            {"pages":[{"number":1,"text":"Atomicidad: la transacción se ejecuta completa o nada."}],
             "coveredTopics":[{"topicId":10,"evidence":"atomicidad la transaccion se ejecuta completa o nada"}]}
        """.trimIndent())
        assertEquals(listOf(10L), StudyAiPolicy.parseAnalysis(root, topics, 1).coveredTopics.map { it.topicId })
    }

    /** Una pizarra vacía produce una página marcada como ilegible, no un error. */
    @Test
    fun `pagina vacia se marca como ilegible`() {
        val root = json.readTree("""{"pages":[{"number":1,"text":""}]}""")
        assertEquals(StudyAiPolicy.ILLEGIBLE_PAGE, StudyAiPolicy.parsePages(root, 1).single().text)
    }

    /** Si falta coveredTopics, se asume que no hay temas cubiertos. */
    @Test
    fun `coveredTopics ausente equivale a ninguno`() {
        val root = json.readTree("""{"pages":[{"number":1,"text":"Texto"}]}""")
        assertEquals(0, StudyAiPolicy.parseAnalysis(root, topics, 1).coveragePercent)
    }

    @Test
    fun `rechaza archivos que no son imagenes`() {
        assertFailsWith<StudyFailure> {
            StudyAiPolicy.validateImages(listOf(StudyImage("image/png", "No soy una imagen".toByteArray())))
        }
    }

    @Test
    fun `rechaza solicitudes sin imagenes`() {
        val error = assertFailsWith<StudyFailure> { StudyAiPolicy.validateImages(emptyList()) }
        assertEquals(StudyFailureKind.BAD_INPUT, error.kind)
    }

    /** Faltan páginas: la estructura es inutilizable y sí se rechaza. */
    @Test
    fun `rechaza una respuesta sin todas las paginas`() {
        val root = json.readTree("""{"pages":[{"number":1,"text":"Primera página"}],"coveredTopics":[]}""")
        val error = assertFailsWith<StudyFailure> { StudyAiPolicy.parseAnalysis(root, topics, 2) }
        assertEquals(StudyFailureKind.PROVIDER_ERROR, error.kind)
    }
}
