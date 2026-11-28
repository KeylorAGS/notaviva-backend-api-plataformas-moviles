package moviles.proyecto.notaviva_backend.studyai

import moviles.proyecto.notaviva_backend.entity.*
import moviles.proyecto.notaviva_backend.repository.*
import moviles.proyecto.notaviva_backend.service.*
import moviles.proyecto.notaviva_backend.exception.ResourceConflictException
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID
import kotlin.test.*

@SpringBootTest
@Transactional
class StudyLifecycleRegressionTest {
    @Autowired lateinit var store: StudyAnalysisStore
    @Autowired lateinit var analyses: StudyAnalysisRepository
    @Autowired lateinit var users: UserRepository
    @Autowired lateinit var notes: NoteRepository
    @Autowired lateinit var courses: CourseService
    @Autowired lateinit var topics: TopicService

    private fun fixture(): Triple<User, Course, Topic> {
        val user = users.saveAndFlush(User(email = "nv13-${UUID.randomUUID()}@example.com", password = "fixture"))
        val course = courses.create("Curso NV13", user.id)
        return Triple(user, course, topics.create(course.id, "JWT", user.id))
    }

    @Test fun `fallo conserva auditoria pero no crea apunte ni bloquea nuevos temas`() {
        val (user, course, topic) = fixture()
        val pending = store.begin(course.id, user.id, "Fallará", listOf(TopicSnapshot(topic.id, topic.name)))
        assertNull(pending.noteId)
        val count = notes.count()
        store.fail(pending.id, user.id)
        val failed = store.findOne(pending.id, user.id)
        assertEquals(AnalysisStatus.FAILED, failed.status)
        assertNull(failed.noteId)
        assertEquals(count, notes.count())
        assertEquals("OAuth", topics.create(course.id, "OAuth", user.id).name)
    }

    @Test fun `un analisis activo protege el snapshot contra cambios de temario`() {
        val (user, course, topic) = fixture()
        store.begin(course.id, user.id, "En curso", listOf(TopicSnapshot(topic.id, topic.name)))
        assertFailsWith<ResourceConflictException> { topics.rename(topic.id, "Otro", user.id) }
    }

    @Test fun `consulta recupera processing obsoleto sin crear note`() {
        val (user, course, topic) = fixture()
        val pending = store.begin(course.id, user.id, "Interrumpido", listOf(TopicSnapshot(topic.id, topic.name)))
        analyses.findById(pending.id).orElseThrow().also {
            it.createdAt = Instant.now().minusSeconds(600)
            analyses.saveAndFlush(it)
        }
        assertEquals(AnalysisStatus.FAILED, store.findOne(pending.id, user.id).status)
        assertEquals("OAuth", topics.create(course.id, "OAuth", user.id).name)
    }

    @Test fun `solo complete crea note, bloquea renombrar y permite agregar temas`() {
        val (user, course, topic) = fixture()
        val pending = store.begin(course.id, user.id, "Válido", listOf(TopicSnapshot(topic.id, topic.name)))
        val result = AnalysisOutput(listOf(TranscribedPage(1, "JWT es un token firmado")),
            listOf(CoveredTopic(topic.id, "JWT es un token firmado")), emptyList(), 100)
        val complete = store.complete(pending.id, user.id, result)
        assertNotNull(complete.noteId)
        assertEquals("JWT es un token firmado", notes.findById(checkNotNull(complete.noteId)).orElseThrow().imagesJson.single().transcription)
        assertFailsWith<ResourceConflictException> { topics.rename(topic.id, "Otro", user.id) }
        assertEquals("Otro", topics.create(course.id, "Otro", user.id).name)
    }

    @Test fun `rechaza snapshot que cambio antes de begin`() {
        val (user, course, topic) = fixture()
        val old = listOf(TopicSnapshot(topic.id, topic.name))
        topics.rename(topic.id, "JWT actualizado", user.id)
        val error = assertFailsWith<StudyFailure> { store.begin(course.id, user.id, "Viejo", old) }
        assertEquals(StudyFailureKind.CONFLICT, error.kind)
    }
}
