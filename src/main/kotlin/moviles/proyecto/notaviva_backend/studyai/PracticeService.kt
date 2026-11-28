package moviles.proyecto.notaviva_backend.studyai

import moviles.proyecto.notaviva_backend.entity.*
import moviles.proyecto.notaviva_backend.repository.*
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.json.JsonMapper
import java.util.UUID

data class StartPractice(val attemptId: String = "",val topicId: Long = 0)
data class PracticeAnswer(val index: Int = -1,val choice: Int = -1)
data class PublicQuestion(val question: String,val options: List<String>)
data class AnswerFeedback(val index: Int,val choice: Int,val correctIndex: Int,val explanation: String)
data class PracticeView(val id: String,val analysisId: Long,val topicId: Long,val total: Int,
    val answered: Int,val question: PublicQuestion?,val feedback: List<AnswerFeedback>,val score: Int?,val createdAt: String)

@Service
@Transactional
class PracticeService(private val db: JdbcTemplate,private val json: JsonMapper,private val store: StudyAnalysisStore,
    private val quizzes: QuizRepository,private val results: QuizResultRepository,
    private val topics: TopicRepository,private val users: UserRepository) {
    private data class Row(val id: String,val analysis: Long,val topic: Long,val quiz: Long,
        val questions: List<PracticeQuestion>,val answers: List<Int>,val date: String)
    fun start(actor: Long,analysisId: Long,request: StartPractice): PracticeView {
        try { UUID.fromString(request.attemptId) } catch(_: Exception) { bad("Identificador de intento inválido") }
        val analysis=store.findOne(analysisId,actor)
        // El candado de curso tomado por store.findOne serializa el inicio de intentos de este curso.
        val exists=db.queryForObject("SELECT count(*) FROM study_attempt WHERE id=?",Long::class.java,request.attemptId)?:0
        if(exists>0) {
            val prior=read(actor,request.attemptId)
            if(prior.analysis!=analysisId || prior.topic!=request.topicId) bad("El identificador ya pertenece a otro intento")
            return view(prior)
        }
        val material=analysis.reinforcements.firstOrNull { it.topicId==request.topicId }
            ?: bad("Generá primero el refuerzo del tema")
        val quiz=quizzes.saveAndFlush(Quiz(topic=topics.findById(request.topicId).orElseThrow(),
            questionsJson=material.questions.map { q -> QuizQuestion(statement=q.question,
                options=q.options.mapIndexed { i,s -> QuizOption(s,i==q.correctIndex) }) }))
        db.update("INSERT INTO study_attempt(id,owner_id,analysis_id,topic_id,quiz_id,questions_json) VALUES(?,?,?,?,?,?)",
            request.attemptId,actor,analysisId,request.topicId,quiz.id,json.writeValueAsString(material.questions))
        return view(read(actor,request.attemptId))
    }
    fun answer(actor: Long,id: String,request: PracticeAnswer): PracticeView {
        val row=read(actor,id)
        val q=row.questions.getOrNull(request.index)?:bad("Pregunta inválida")
        if(request.choice !in q.options.indices) bad("Opción inválida")
        if(request.index<row.answers.size) {
            if(row.answers[request.index]!=request.choice) bad("La respuesta ya fue registrada")
            return view(row)
        }
        if(request.index!=row.answers.size) bad("Respondé las preguntas en orden")
        val answers=row.answers+request.choice
        db.update("UPDATE study_attempt SET answers_json=? WHERE id=?",json.writeValueAsString(answers),id)
        if(answers.size==row.questions.size) {
            val score=score(row.questions,answers)
            val result=results.saveAndFlush(QuizResult(quiz=quizzes.findById(row.quiz).orElseThrow(),
                user=users.findById(actor).orElseThrow(),score=score))
            db.update("UPDATE study_attempt SET result_id=? WHERE id=?",result.id,id)
        }
        return view(row.copy(answers=answers))
    }
    fun get(actor: Long,id: String)=view(read(actor,id))
    fun history(actor: Long,page: Int): List<PracticeView> {
        if(page !in 0..10000) bad("Página inválida")
        return db.query("SELECT id FROM study_attempt WHERE owner_id=? ORDER BY created_at DESC,id DESC LIMIT 20 OFFSET ?",
            {rs,_ -> rs.getString(1)},actor,page*20).map { view(read(actor,it)) }
    }
    private fun read(actor: Long,id: String): Row {
        val row=db.query("SELECT * FROM study_attempt WHERE id=? AND owner_id=? FOR UPDATE",{rs,_ ->
            Row(rs.getString("id"),rs.getLong("analysis_id"),rs.getLong("topic_id"),rs.getLong("quiz_id"),
                json.readValue(rs.getString("questions_json"),Array<PracticeQuestion>::class.java).toList(),
                json.readValue(rs.getString("answers_json"),Array<Int>::class.java).toList(),
                rs.getTimestamp("created_at").toInstant().toString()) },id,actor).firstOrNull()
            ?:throw StudyFailure(StudyFailureKind.NOT_FOUND,"Intento no encontrado")
        // Propietario y acceso al curso siguen siendo obligatorios.
        return row
    }
    private fun view(row: Row): PracticeView {
        val next=row.questions.getOrNull(row.answers.size)
        return PracticeView(row.id,row.analysis,row.topic,row.questions.size,row.answers.size,
            next?.let { PublicQuestion(it.question,it.options) },row.answers.mapIndexed { i,a ->
                AnswerFeedback(i,a,row.questions[i].correctIndex,row.questions[i].explanation) },
            if(next==null) score(row.questions,row.answers) else null,row.date)
    }
    private fun score(q: List<PracticeQuestion>,a: List<Int>)=a.indices.count { a[it]==q[it].correctIndex }*100/q.size
    private fun bad(message: String): Nothing=throw StudyFailure(StudyFailureKind.BAD_INPUT,message)
}
