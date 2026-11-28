package moviles.proyecto.notaviva_backend.studyai
import moviles.proyecto.notaviva_backend.entity.User
import moviles.proyecto.notaviva_backend.repository.*
import moviles.proyecto.notaviva_backend.service.*
import moviles.proyecto.notaviva_backend.exception.InputException
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
import kotlin.test.*
@SpringBootTest
@Transactional
class PracticePersistenceTest {
    @Autowired lateinit var users:UserRepository
    @Autowired lateinit var courses:CourseService
    @Autowired lateinit var topics:TopicService
    @Autowired lateinit var store:StudyAnalysisStore
    @Autowired lateinit var service:PracticeService
    @Autowired lateinit var results:QuizResultRepository
    private fun user()=users.saveAndFlush(User(email="nv19-${UUID.randomUUID()}@example.com",password="fixture"))
    @Test fun `respuestas se validan en orden y reintentar no duplica resultado`() {
        val u=user();val c=courses.create("Curso NV19",u.id);val t=topics.create(c.id,"Redes",u.id)
        val a=store.begin(c.id,u.id,"Apunte",listOf(TopicSnapshot(t.id,t.name)))
        store.complete(a.id,u.id,AnalysisOutput(listOf(TranscribedPage(1,"Texto de otro tema")),emptyList(),listOf(t.id),0))
        store.saveReinforcement(a.id,u.id,ReinforcementOutput(t.id,"Explicación para la práctica",
            List(3){StudyCard("Pregunta de tarjeta","Respuesta de tarjeta")},
            List(3){PracticeQuestion("Pregunta de redes número $it",listOf("A","B","C","D"),1,"La opción B es correcta")}))
        val key=UUID.randomUUID().toString()
        val first=service.start(u.id,a.id,StartPractice(key,t.id))
        assertEquals(0,first.answered);assertTrue(first.feedback.isEmpty());assertNull(first.score)
        assertEquals(first.id,service.start(u.id,a.id,StartPractice(key,t.id)).id)
        service.answer(u.id,key,PracticeAnswer(0,1));service.answer(u.id,key,PracticeAnswer(1,0))
        val before=results.count()
        val completed=service.answer(u.id,key,PracticeAnswer(2,1))
        assertEquals(66,completed.score);assertNull(completed.question)
        assertEquals(before+1,results.count())
        assertEquals(completed,service.answer(u.id,key,PracticeAnswer(2,1)))
        assertEquals(before+1,results.count())
        assertEquals(66,service.history(u.id,0).single().score)
        assertEquals(StudyFailureKind.NOT_FOUND,assertFailsWith<StudyFailure>{service.get(user().id,key)}.kind)
    }
    @Test fun `no permite mas de cien temas`() {
        val u=user();val c=courses.create("Límite",u.id)
        repeat(100){topics.create(c.id,"Tema $it",u.id)}
        assertFailsWith<InputException>{topics.create(c.id,"Tema 101",u.id)}
    }
}
