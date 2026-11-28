package moviles.proyecto.notaviva_backend.repository

import jakarta.persistence.EntityManager
import moviles.proyecto.notaviva_backend.entity.*
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import kotlin.test.*

/** Integra PostgreSQL real, claves foráneas y serialización JSON; revierte cada prueba. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class StudyRepositoriesTest {
    @Autowired lateinit var users: UserRepository
    @Autowired lateinit var courses: CourseRepository
    @Autowired lateinit var topics: TopicRepository
    @Autowired lateinit var notes: NoteRepository
    @Autowired lateinit var quizzes: QuizRepository
    @Autowired lateinit var results: QuizResultRepository
    @Autowired lateinit var notifications: NotificationRepository
    @Autowired lateinit var entityManager: EntityManager

    /** Comprueba que JSON se recupera desde PostgreSQL, no de la caché de Hibernate. */
    @Test
    fun `persiste paginas cobertura preguntas y relaciones`() {
        val owner = users.saveAndFlush(User(email = "owner-study@una.ac.cr", password = "fixture"))
        val other = users.saveAndFlush(User(email = "other-study@una.ac.cr", password = "fixture"))
        val course = courses.saveAndFlush(Course(name = "Curso prueba", createdBy = owner))
        val topic = topics.saveAndFlush(Topic(course = course, name = "JWT",
            flashcardsJson = listOf(Flashcard("Qué autentica", "Una credencial"))))
        val note = notes.saveAndFlush(Note(course = course, user = owner, content = "Página uno",
            imagesJson = listOf(NoteImage("private/page-1.jpg", 1, "Página uno")),
            gapsJson = listOf(TopicCoverage(topic.id, true))))
        val quiz = quizzes.saveAndFlush(Quiz(topic = topic, questionsJson = listOf(
            QuizQuestion("Elija una", options = listOf(QuizOption("Correcta", true), QuizOption("Otra", false)))
        )))
        results.saveAndFlush(QuizResult(quiz = quiz, user = owner, score = 100))
        notifications.saveAndFlush(Notification(user = owner, message = "Apunte listo"))
        entityManager.clear()
        val loaded = notes.findByIdAndUserId(note.id, owner.id).orElseThrow()
        assertEquals("Página uno", loaded.imagesJson.single().transcription)
        assertEquals(1, loaded.imagesJson.single().order)
        assertEquals(topic.id, loaded.gapsJson.single().topicId)
        assertTrue(loaded.gapsJson.single().covered)
        assertTrue(notes.findByIdAndUserId(note.id, other.id).isEmpty)
        assertEquals("Una credencial", topics.findById(topic.id).orElseThrow().flashcardsJson.single().answer)
        assertTrue(quizzes.findById(quiz.id).orElseThrow().questionsJson.single().options.first().isCorrect)
        assertEquals(100, results.findByQuizIdAndUserIdOrderByDateDesc(quiz.id, owner.id).single().score)
        assertTrue(results.findByQuizIdAndUserIdOrderByDateDesc(quiz.id, other.id).isEmpty())
        assertEquals(1L, notifications.countByUserIdAndIsReadFalse(owner.id))
    }

    /** Comprueba que leer un aviso cambia el contador del destinatario correcto. */
    @Test
    fun `lectura de avisos no altera la bandeja de otro usuario`() {
        val owner = users.saveAndFlush(User(email = "notification-owner@una.ac.cr", password = "fixture"))
        val other = users.saveAndFlush(User(email = "notification-other@una.ac.cr", password = "fixture"))
        val notice = notifications.saveAndFlush(Notification(user = owner, message = "Listo"))
        assertTrue(notifications.findByIdAndUserId(notice.id, other.id).isEmpty)
        notice.isRead = true
        notifications.saveAndFlush(notice)
        assertEquals(0L, notifications.countByUserIdAndIsReadFalse(owner.id))
        assertTrue(notifications.findByUserIdOrderByDateDesc(other.id).isEmpty())
    }
}
