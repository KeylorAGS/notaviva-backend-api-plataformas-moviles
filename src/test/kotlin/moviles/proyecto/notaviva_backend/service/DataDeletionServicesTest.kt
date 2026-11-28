package moviles.proyecto.notaviva_backend.service

import moviles.proyecto.notaviva_backend.entity.Course
import moviles.proyecto.notaviva_backend.entity.Note
import moviles.proyecto.notaviva_backend.entity.Role
import moviles.proyecto.notaviva_backend.entity.Topic
import moviles.proyecto.notaviva_backend.entity.User
import moviles.proyecto.notaviva_backend.exception.InputException
import moviles.proyecto.notaviva_backend.exception.MissingResourceException
import moviles.proyecto.notaviva_backend.exception.ResourceAccessException
import moviles.proyecto.notaviva_backend.exception.ResourceConflictException
import moviles.proyecto.notaviva_backend.repository.CourseProgressRepository
import moviles.proyecto.notaviva_backend.repository.NoteRepository
import moviles.proyecto.notaviva_backend.repository.RoleRepository
import moviles.proyecto.notaviva_backend.repository.UserRepository
import moviles.proyecto.notaviva_backend.studyai.*
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Borrado de cursos, temas, análisis y cuentas: orden de las relaciones, propiedad y progreso. */
@SpringBootTest
@Transactional
class DataDeletionServicesTest {
    @Autowired lateinit var users: UserRepository
    @Autowired lateinit var roles: RoleRepository
    @Autowired lateinit var encoder: PasswordEncoder
    @Autowired lateinit var courses: CourseService
    @Autowired lateinit var topics: TopicService
    @Autowired lateinit var courseDeletion: CourseDeletionService
    @Autowired lateinit var accountDeletion: AccountDeletionService
    @Autowired lateinit var store: StudyAnalysisStore
    @Autowired lateinit var analyses: StudyAnalysisRepository
    @Autowired lateinit var notes: NoteRepository
    @Autowired lateinit var progress: CourseProgressRepository
    @Autowired lateinit var db: JdbcTemplate

    private fun user(prefix: String, role: String? = null, password: String = "fixture"): User {
        val roleSet = role?.let { name -> mutableSetOf(roles.findByName(name).orElseGet { roles.saveAndFlush(Role(name = name)) }) } ?: mutableSetOf()
        return users.saveAndFlush(User(email = "$prefix-${UUID.randomUUID()}@example.com",
            password = checkNotNull(encoder.encode(password)), roles = roleSet))
    }

    private fun count(table: String, where: String, vararg args: Any): Int =
        db.queryForObject("SELECT count(*) FROM $table WHERE $where", Int::class.java, *args) ?: 0

    /** Análisis COMPLETED con su apunte, que cubre los temas indicados. */
    private fun completedAnalysis(owner: User, course: Course, all: List<Topic>, covered: List<Topic>): StudyAnalysis {
        val note = notes.saveAndFlush(Note(course = course, user = owner, content = "texto"))
        val result = AnalysisOutput(
            pages = listOf(TranscribedPage(1, "texto")),
            coveredTopics = covered.map { CoveredTopic(it.id, "texto") },
            missingTopicIds = all.filterNot { it in covered }.map { it.id },
            coveragePercent = covered.size * 100 / all.size)
        return analyses.saveAndFlush(StudyAnalysis(note = note, courseId = course.id, ownerId = owner.id, title = "Apunte",
            status = AnalysisStatus.COMPLETED, topicSnapshot = all.map { TopicSnapshot(it.id, it.name) }, result = result))
    }

    /** Recorre TODA la cadena de relaciones sin cascada: prácticas, quizzes, resultados, borradores, fotos y avisos. */
    @Test
    fun `eliminar un curso borra temas, apuntes, analisis, practicas, borradores y avisos`() {
        val owner = user("own")
        val course = courses.create("Redes", owner.id)
        val t1 = topics.create(course.id, "Capas", owner.id)
        val t2 = topics.create(course.id, "TCP", owner.id)
        val analysis = completedAnalysis(owner, course, listOf(t1, t2), listOf(t1))
        val quizId = db.queryForObject("INSERT INTO quiz(topic_id, generated_at, questions_json) VALUES (?, now(), '[]') RETURNING id", Long::class.java, t2.id)!!
        val resultId = db.queryForObject("INSERT INTO quiz_result(quiz_id, user_id, score, date) VALUES (?, ?, 80, now()) RETURNING id", Long::class.java, quizId, owner.id)!!
        db.update("INSERT INTO study_attempt(id, owner_id, analysis_id, topic_id, quiz_id, questions_json, answers_json, result_id) VALUES (?,?,?,?,?,'[]','[]',?)",
            UUID.randomUUID().toString(), owner.id, analysis.id, t2.id, quizId, resultId)
        val draftId = UUID.randomUUID().toString()
        db.update("INSERT INTO study_draft(id, owner_id, course_id, title, pages_json, analysis_id) VALUES (?,?,?,?,'[]',?)", draftId, owner.id, course.id, "Borrador", analysis.id)
        db.update("INSERT INTO study_draft_image(draft_id, page_number, mime_type, image_data) VALUES (?,1,'image/png',?)", draftId, byteArrayOf(1, 2, 3))
        db.update("INSERT INTO notification(user_id, is_read, message, date, source_key) VALUES (?, false, 'Análisis listo', now(), ?)", owner.id, "analysis-${analysis.id}")

        courseDeletion.delete(course.id, owner.id)

        assertEquals(0, count("courses", "id = ?", course.id))
        assertEquals(0, count("topic", "course_id = ?", course.id))
        assertEquals(0, count("note", "course_id = ?", course.id))
        assertEquals(0, count("study_ai_analysis", "course_id = ?", course.id))
        assertEquals(0, count("study_attempt", "analysis_id = ?", analysis.id))
        assertEquals(0, count("quiz", "id = ?", quizId))
        assertEquals(0, count("quiz_result", "id = ?", resultId))
        assertEquals(0, count("study_draft", "id = ?", draftId))
        assertEquals(0, count("study_draft_image", "draft_id = ?", draftId))
        assertEquals(0, count("notification", "source_key = ?", "analysis-${analysis.id}"))
        assertEquals(0, count("course_progress", "course_id = ?", course.id))
        assertEquals(1, count("users", "id = ?", owner.id)) // la cuenta no se toca
    }

    @Test
    fun `solo el creador elimina el curso y uno inexistente responde 404`() {
        val owner = user("o2"); val other = user("x2")
        val course = courses.create("Privado", owner.id)
        assertFailsWith<ResourceAccessException> { courseDeletion.delete(course.id, other.id) }
        assertFailsWith<MissingResourceException> { courseDeletion.delete(999_999_999, owner.id) }
        assertEquals(1, count("courses", "id = ?", course.id))
    }

    @Test
    fun `un curso con un analisis en curso no se elimina`() {
        val owner = user("o3")
        val course = courses.create("Ocupado", owner.id)
        val topic = topics.create(course.id, "Tema", owner.id)
        analyses.saveAndFlush(StudyAnalysis(courseId = course.id, ownerId = owner.id, title = "En curso",
            status = AnalysisStatus.PROCESSING, topicSnapshot = listOf(TopicSnapshot(topic.id, topic.name))))
        assertFailsWith<ResourceConflictException> { courseDeletion.delete(course.id, owner.id) }
        assertEquals(1, count("courses", "id = ?", course.id))
    }

    @Test
    fun `un tema se elimina sin apuntes y se bloquea cuando el curso ya tiene apuntes`() {
        val owner = user("o4")
        val course = courses.create("Temas", owner.id)
        val t1 = topics.create(course.id, "A", owner.id)
        val t2 = topics.create(course.id, "B", owner.id)
        topics.delete(t1.id, owner.id)
        assertEquals(1, count("topic", "course_id = ?", course.id))
        completedAnalysis(owner, course, listOf(t2), listOf(t2))
        assertFailsWith<ResourceConflictException> { topics.delete(t2.id, owner.id) }
        assertFailsWith<ResourceAccessException> { topics.delete(t2.id, user("x4").id) }
    }

    @Test
    fun `eliminar un analisis recalcula el progreso del curso y borra su apunte`() {
        val owner = user("o5")
        val course = courses.create("Progreso", owner.id)
        val t1 = topics.create(course.id, "A", owner.id)
        val t2 = topics.create(course.id, "B", owner.id)
        val a1 = completedAnalysis(owner, course, listOf(t1, t2), listOf(t1))
        val a2 = completedAnalysis(owner, course, listOf(t1, t2), listOf(t2))
        val cache = progress.findByCourseIdAndUserId(course.id, owner.id).get()
        cache.coveragePercent = 100
        progress.saveAndFlush(cache)

        assertFailsWith<StudyFailure> { store.delete(a1.id, user("x5").id) } // ajeno: 404, no se revela
        store.delete(a1.id, owner.id)
        assertEquals(50, progress.findByCourseIdAndUserId(course.id, owner.id).get().coveragePercent)
        assertEquals(0, count("study_ai_analysis", "id = ?", a1.id))
        assertEquals(1, count("note", "course_id = ?", course.id))

        store.delete(a2.id, owner.id)
        assertEquals(0, progress.findByCourseIdAndUserId(course.id, owner.id).get().coveragePercent)
        assertFailsWith<StudyFailure> { store.delete(a2.id, owner.id) } // ya no existe
    }

    @Test
    fun `eliminar la cuenta exige la contrasena, rechaza admins y borra todo lo asociado`() {
        val owner = user("o6", password = "Clave12345")
        val course = courses.create("Mio", owner.id)
        val topic = topics.create(course.id, "T", owner.id)
        completedAnalysis(owner, course, listOf(topic), listOf(topic))

        assertFailsWith<InputException> { accountDeletion.delete(owner.id, "otra-clave") }
        assertEquals(1, count("users", "id = ?", owner.id))

        accountDeletion.delete(owner.id, "Clave12345")
        assertEquals(0, count("users", "id = ?", owner.id))
        assertEquals(0, count("courses", "id = ?", course.id))
        assertEquals(0, count("note", "user_id = ?", owner.id))
        assertEquals(0, count("study_ai_analysis", "owner_id = ?", owner.id))
        assertEquals(0, count("user_role", "user_id = ?", owner.id))

        val admin = user("adm", role = "ADMIN", password = "Clave12345")
        assertFailsWith<ResourceConflictException> { accountDeletion.delete(admin.id, "Clave12345") }
        assertEquals(1, count("users", "id = ?", admin.id))
    }
}
