package moviles.proyecto.notaviva_backend.studyai

import moviles.proyecto.notaviva_backend.entity.*
import moviles.proyecto.notaviva_backend.repository.*
import moviles.proyecto.notaviva_backend.service.CourseService
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.transaction.annotation.Transactional
import kotlin.test.*

/** Comprueba Note, privacidad y caché sobre PostgreSQL; no consume Gemini. */
@SpringBootTest
@Transactional
class StudyAnalysisPersistenceTest {
    @Autowired lateinit var store: StudyAnalysisStore
    @Autowired lateinit var users: UserRepository
    @Autowired lateinit var topics: TopicRepository
    @Autowired lateinit var notes: NoteRepository
    @Autowired lateinit var progress: CourseProgressRepository
    @Autowired lateinit var courses: CourseService

    private fun fixture(): Triple<User, Course, List<Topic>> {
        val user = users.saveAndFlush(User(email = "persist-${java.util.UUID.randomUUID()}@una.ac.cr", password = "fixture"))
        val course = courses.create("Curso de prueba", user.id)
        val rows = topics.saveAllAndFlush(listOf(Topic(course = course, name = "JWT"), Topic(course = course, name = "OAuth")))
        return Triple(user, course, rows)
    }

    private fun output(rows: List<Topic>, covered: Long): AnalysisOutput = AnalysisOutput(
        pages = listOf(TranscribedPage(1, "Texto del apunte verificado")),
        coveredTopics = listOf(CoveredTopic(covered, "Texto del apunte verificado")),
        missingTopicIds = rows.map { it.id }.filterNot { it == covered },
        coveragePercent = 50
    )

    @Test fun `guarda paginas brechas y acumula cobertura sin duplicados`() {
        val (user, course, rows) = fixture()
        val snapshot = rows.map { TopicSnapshot(it.id, it.name) }
        val first = store.begin(course.id, user.id, "Primero", snapshot)
        val completed = store.complete(first.id, user.id, output(rows, rows[0].id))
        val note = notes.findById(checkNotNull(completed.noteId)).orElseThrow()
        assertEquals("Texto del apunte verificado", note.imagesJson.single().transcription)
        assertEquals(1, note.gapsJson.count { it.covered })
        assertEquals(50, progress.findByCourseIdAndUserId(course.id, user.id).orElseThrow().coveragePercent)
        val second = store.begin(course.id, user.id, "Repetido", snapshot)
        store.complete(second.id, user.id, output(rows, rows[0].id))
        assertEquals(50, progress.findByCourseIdAndUserId(course.id, user.id).orElseThrow().coveragePercent)
        val third = store.begin(course.id, user.id, "Otro tema", snapshot)
        store.complete(third.id, user.id, output(rows, rows[1].id))
        assertEquals(100, progress.findByCourseIdAndUserId(course.id, user.id).orElseThrow().coveragePercent)
    }

    @Test fun `un fallo no incrementa cobertura ni revela apuntes ajenos`() {
        val (user, course, rows) = fixture()
        val pending = store.begin(course.id, user.id, "Pendiente", rows.map { TopicSnapshot(it.id, it.name) })
        store.fail(pending.id, user.id)
        assertEquals(AnalysisStatus.FAILED, store.findOne(pending.id, user.id).status)
        assertEquals(0, progress.findByCourseIdAndUserId(course.id, user.id).orElseThrow().coveragePercent)
        val other = users.saveAndFlush(User(email = "other-${java.util.UUID.randomUUID()}@una.ac.cr", password = "fixture"))
        val error = assertFailsWith<StudyFailure> { store.findOne(pending.id, other.id) }
        assertEquals(StudyFailureKind.NOT_FOUND, error.kind)
    }

    @Test fun `usuario de otro curso conserva progreso independiente`() {
        val (firstUser, firstCourse, firstTopics) = fixture()
        val (secondUser, secondCourse, _) = fixture()
        val pending = store.begin(firstCourse.id, firstUser.id, "Apunte", firstTopics.map { TopicSnapshot(it.id, it.name) })
        store.complete(pending.id, firstUser.id, output(firstTopics, firstTopics[0].id))
        assertEquals(0, progress.findByCourseIdAndUserId(secondCourse.id, secondUser.id).orElseThrow().coveragePercent)
    }
}
