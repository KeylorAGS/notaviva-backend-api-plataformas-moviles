package moviles.proyecto.notaviva_backend.studyai

import tools.jackson.databind.JsonNode
import java.io.ByteArrayInputStream
import java.text.Normalizer
import java.util.Locale
import javax.imageio.ImageIO

/**
 * Límites y validación de las respuestas de IA.
 * Regla P0: un dato dudoso se DESCARTA (p. ej. un tema sin evidencia) en vez de tumbar todo el análisis;
 * solo se rechaza la respuesta cuando su estructura es inutilizable.
 */
object StudyAiPolicy {
    /** Máximo de páginas por apunte. */
    const val MAX_IMAGES = 3
    /** Máximo por imagen (2 MiB). */
    const val MAX_FILE_BYTES = 2 * 1024 * 1024
    /** Máximo por solicitud (6 MiB). */
    const val MAX_TOTAL_BYTES = 6 * 1024 * 1024
    /** Máximo de píxeles por imagen. */
    const val MAX_PIXELS = 16_000_000L
    /** Máximo de caracteres por página transcrita. */
    const val MAX_PAGE_CHARS = 12000
    /** Texto que reemplaza una página sin contenido legible (pizarra vacía, foto borrosa). */
    const val ILLEGIBLE_PAGE = "[sin texto legible]"

    /** Valida cantidad, peso, formato real y resolución de las imágenes. @param images imágenes recibidas. */
    fun validateImages(images: List<StudyImage>) {
        if (images.size !in 1..MAX_IMAGES) badInput("Envíe entre 1 y 3 imágenes")
        if (images.sumOf { it.bytes.size.toLong() } > MAX_TOTAL_BYTES) badInput("Las imágenes superan 6 MiB en total")
        images.forEach { image ->
            if (image.bytes.isEmpty() || image.bytes.size > MAX_FILE_BYTES) badInput("Cada imagen debe pesar como máximo 2 MiB")
            val expectedFormat = when (image.mimeType) {
                "image/jpeg" -> "JPEG"
                "image/png" -> "PNG"
                else -> badInput("Solo se aceptan imágenes JPEG o PNG")
            }
            val input = ImageIO.createImageInputStream(ByteArrayInputStream(image.bytes))
                ?: badInput("No se pudo leer la imagen")
            input.use { stream ->
                val readers = ImageIO.getImageReaders(stream)
                if (!readers.hasNext()) badInput("El archivo no contiene una imagen válida")
                val reader = readers.next()
                try {
                    reader.setInput(stream, true, true)
                    if (!reader.formatName.equals(expectedFormat, ignoreCase = true)) badInput("El contenido no coincide con el tipo de imagen")
                    val width = reader.getWidth(0)
                    val height = reader.getHeight(0)
                    if (width <= 0 || height <= 0 || width.toLong() * height.toLong() > MAX_PIXELS) {
                        badInput("La imagen supera el límite de 16 megapíxeles")
                    }
                } finally {
                    reader.dispose()
                }
            }
        }
    }

    /**
     * Lee solo las páginas transcritas. Una página vacía se marca como ilegible en vez de fallar.
     * @param root JSON devuelto por la IA. @param pageCount páginas enviadas.
     * @return páginas numeradas 1..pageCount en el orden recibido.
     */
    fun parsePages(root: JsonNode, pageCount: Int): List<TranscribedPage> {
        val nodes = root.path("pages")
        if (!nodes.isArray || nodes.size() != pageCount) invalidProvider()
        // El orden del arreglo manda; el número que escriba el modelo no invalida la respuesta.
        return nodes.toList().mapIndexed { index, node ->
            val raw = node.path("text").let { if (it.isString) it.asString().trim() else "" }
            TranscribedPage(number = index + 1, text = raw.ifBlank { ILLEGIBLE_PAGE }.take(MAX_PAGE_CHARS))
        }
    }

    /**
     * Interpreta transcripción + cobertura. Temas con ID ajeno, repetidos o sin evidencia verificable se descartan.
     * @param topics temario del curso. @param pageCount páginas enviadas.
     * @return resultado con cobertura calculada por el servidor, nunca por la IA.
     */
    fun parseAnalysis(root: JsonNode, topics: List<TopicSnapshot>, pageCount: Int): AnalysisOutput {
        val pages = parsePages(root, pageCount)
        val transcript = matchable(pages.joinToString(" ") { it.text })
        val allowedIds = topics.map { it.id }.toSet()
        val seen = mutableSetOf<Long>()
        val coveredNodes = root.path("coveredTopics").let { if (it.isArray) it.toList() else emptyList() }
        val covered = coveredNodes.mapNotNull { node ->
            val idNode = node.path("topicId")
            val topicId = if (idNode.isIntegralNumber && idNode.canConvertToLong()) idNode.asLong() else return@mapNotNull null
            val evidence = node.path("evidence").let { if (it.isString) it.asString().trim().take(2000) else "" }
            val probe = matchable(evidence)
            if (topicId !in allowedIds || topicId in seen || probe.length < 5 || !transcript.contains(probe)) return@mapNotNull null
            seen += topicId
            CoveredTopic(topicId, evidence)
        }
        val coveredIds = covered.map { it.topicId }.toSet()
        return AnalysisOutput(
            pages = pages,
            coveredTopics = covered,
            missingTopicIds = topics.map { it.id }.filterNot { it in coveredIds },
            coveragePercent = CoverageCalculator.percentage(allowedIds, coveredIds)
        )
    }

    /**
     * Valida el material de refuerzo. Elementos defectuosos se descartan; si quedan menos de 3 tarjetas
     * o 3 preguntas válidas, la respuesta se rechaza. @param topicId tema reforzado.
     */
    fun parseReinforcement(root: JsonNode, topicId: Long): ReinforcementOutput {
        val explanation = text(root, "explanation", 20, 12000)
        val cards = list(root, "cards").mapNotNull { node ->
            val front = optionalText(node, "front", 3, 500)
            val back = optionalText(node, "back", 3, 2000)
            if (front == null || back == null) null else StudyCard(front, back)
        }.take(3)
        val questions = list(root, "questions").mapNotNull { node -> question(node) }.take(3)
        if (cards.size < 3 || questions.size < 3) invalidProvider()
        return ReinforcementOutput(topicId = topicId, explanation = explanation, cards = cards, questions = questions)
    }

    /** @return pregunta válida (4 opciones distintas, índice 0..3) o null si debe descartarse. */
    private fun question(node: JsonNode): PracticeQuestion? {
        val statement = optionalText(node, "question", 5, 1000) ?: return null
        val options = list(node, "options").map { if (it.isString) it.asString().trim() else "" }
        if (options.size != 4 || options.any { it.length !in 1..500 } || options.map(::matchable).toSet().size != 4) return null
        val index = node.path("correctIndex")
        if (!index.isIntegralNumber || index.asLong() !in 0L..3L) return null
        val explanation = optionalText(node, "explanation", 5, 2000) ?: return null
        return PracticeQuestion(statement, options, index.asInt(), explanation)
    }

    /** @return elementos del arreglo o lista vacía si el campo no es arreglo. */
    private fun list(node: JsonNode, field: String): List<JsonNode> =
        node.path(field).let { if (it.isArray) it.toList() else emptyList() }

    /** @return texto obligatorio dentro del rango; si no, rechaza la respuesta. */
    private fun text(node: JsonNode, field: String, min: Int, max: Int): String =
        optionalText(node, field, min, max) ?: invalidProvider()

    /** @return texto recortado si cumple el rango, o null. */
    private fun optionalText(node: JsonNode, field: String, min: Int, max: Int): String? {
        val value = node.path(field)
        if (!value.isString) return null
        val result = value.asString().trim()
        return if (result.length in min..max) result else null
    }

    /**
     * Normaliza para comparar evidencia: minúsculas, sin tildes, sin puntuación y espacios simples.
     * Así "Atomicidad: todo o nada." coincide con "atomicidad todo o nada".
     */
    private fun matchable(value: String): String =
        Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .trim()

    /** Error 400 por entrada del usuario. */
    private fun badInput(message: String): Nothing = throw StudyFailure(StudyFailureKind.BAD_INPUT, message)

    /** Error 502 por respuesta del proveedor estructuralmente inutilizable. */
    private fun invalidProvider(): Nothing =
        throw StudyFailure(StudyFailureKind.PROVIDER_ERROR, "La IA devolvió un resultado incompleto. Intentá de nuevo o usá una foto más nítida.")
}
