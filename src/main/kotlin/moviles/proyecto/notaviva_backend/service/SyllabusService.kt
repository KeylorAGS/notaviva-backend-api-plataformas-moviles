package moviles.proyecto.notaviva_backend.service

import moviles.proyecto.notaviva_backend.exception.InputException
import moviles.proyecto.notaviva_backend.repository.CourseRepository
import org.apache.pdfbox.Loader
import org.apache.pdfbox.text.PDFTextStripper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/** Importación del temario: extrae texto (PDF/TXT) y crea los temas que el dueño confirmó. */
@Service
class SyllabusService(
    private val access: CourseAccessService,
    private val topics: TopicService,
    private val courses: CourseRepository
) {
    /** @param bytes archivo recibido. @param contentType tipo declarado. @return texto plano para revisar. */
    @Transactional(readOnly = true)
    fun preview(courseId: Long, actorId: Long, bytes: ByteArray, contentType: String?): String {
        access.requireOwner(courseId, actorId)
        if (bytes.isEmpty() || bytes.size > MAX_BYTES) throw InputException("El temario admite hasta 2 MiB")
        val text = try {
            if (bytes.take(5).toByteArray().contentEquals("%PDF-".toByteArray())) readPdf(bytes) else readText(bytes, contentType)
        } catch (e: InputException) { throw e
        } catch (e: Exception) { throw InputException("No se pudo leer el archivo. Usá un PDF con texto seleccionable o un TXT UTF-8") }
        if (text.isBlank()) throw InputException("No se encontró texto. Para PDF escaneado, copiá el temario manualmente")
        if (text.length > MAX_CHARS) throw InputException("El texto supera 30000 caracteres; dividí el temario")
        return text.trim()
    }

    /**
     * Crea los temas en una sola transacción (todo o nada) y deja el temario en "pending" para moderación.
     * TopicService valida propiedad, duplicados, límite de 100 y análisis en curso. @return temas creados.
     */
    @Transactional
    fun importTopics(courseId: Long, actorId: Long, rawNames: List<String>): Int {
        val course = access.requireOwner(courseId, actorId)
        val names = rawNames.map { it.trim() }
        if (names.size !in 1..100 || names.any { it.length !in 1..120 || it.any(Char::isISOControl) } ||
            names.map { it.lowercase() }.distinct().size != names.size)
            throw InputException("Revisá de 1 a 100 temas únicos, de hasta 120 caracteres cada uno")
        names.forEach { topics.create(courseId, it, actorId) }
        course.syllabusStatus = "pending"
        courses.save(course)
        return names.size
    }

    /** Lee hasta 20 páginas de un PDF sin cifrar. */
    private fun readPdf(bytes: ByteArray): String = Loader.loadPDF(bytes).use { doc ->
        if (doc.isEncrypted || doc.numberOfPages !in 1..20) throw InputException("El PDF debe tener de 1 a 20 páginas y no estar cifrado")
        PDFTextStripper().apply { endPage = 20 }.getText(doc)
    }

    /** Lee texto UTF-8 estricto (rechaza binarios). */
    private fun readText(bytes: ByteArray, contentType: String?): String {
        if (contentType !in listOf("text/plain", "application/octet-stream") || bytes.any { it == 0.toByte() })
            throw InputException("Usá PDF o texto UTF-8")
        return Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString()
    }

    private companion object {
        const val MAX_BYTES = 2 * 1024 * 1024
        const val MAX_CHARS = 30000
    }
}
