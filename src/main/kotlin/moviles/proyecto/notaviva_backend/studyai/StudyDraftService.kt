package moviles.proyecto.notaviva_backend.studyai

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import tools.jackson.databind.json.JsonMapper
import moviles.proyecto.notaviva_backend.service.TopicService
import java.util.UUID

data class DraftView(val id: String, val courseId: Long, val title: String,
    val pages: List<TranscribedPage>, val analysisId: Long?)
data class ConfirmDraft(val pages: List<TranscribedPage> = emptyList())

@Service
class StudyDraftService(private val db: JdbcTemplate, private val json: JsonMapper,
    private val tx: TransactionTemplate, private val topics: TopicService, private val gateway: StudyAiGateway,
    private val store: StudyAnalysisStore, private val budget: AiBudget) {
    fun create(actor: Long, courseId: Long, title: String, images: List<StudyImage>): DraftView {
        if (title.trim().length !in 1..120) bad("Título inválido")
        val snapshot = topics.findByCourse(courseId,actor)
        if (snapshot.size !in 1..100) bad("Este curso todavía no tiene temas. Abrí Mis cursos → el curso → Agregar tema o Importar temario.")
        StudyAiPolicy.validateImages(images)
        val pages = budget.execute(actor) { gateway.transcribe(images) }
        val id = UUID.randomUUID().toString()
        tx.executeWithoutResult {
            db.update("INSERT INTO study_draft(id,owner_id,course_id,title,pages_json) VALUES(?,?,?,?,?)",
                id,actor,courseId,title.trim(),json.writeValueAsString(pages))
            images.forEachIndexed { n,image -> db.update(
                "INSERT INTO study_draft_image(draft_id,page_number,mime_type,image_data) VALUES(?,?,?,?)",
                id,n+1,image.mimeType,image.bytes) }
        }
        return get(actor,id)
    }
    fun get(actor: Long, id: String): DraftView {
        val value = db.query("SELECT * FROM study_draft WHERE id=? AND owner_id=?", { rs,_ ->
            DraftView(rs.getString("id"),rs.getLong("course_id"),rs.getString("title"),
                json.readValue(rs.getString("pages_json"),Array<TranscribedPage>::class.java).toList(),
                rs.getObject("analysis_id")?.let { (it as Number).toLong() }) },id,actor).firstOrNull()
            ?: throw StudyFailure(StudyFailureKind.NOT_FOUND,"Borrador no encontrado")
        topics.findByCourse(value.courseId,actor)
        return value
    }
    fun list(actor: Long, courseId: Long): List<DraftView> {
        topics.findByCourse(courseId,actor)
        return db.query("SELECT id FROM study_draft WHERE owner_id=? AND course_id=? ORDER BY created_at DESC LIMIT 20",
            {rs,_ -> rs.getString(1)},actor,courseId).map { get(actor,it) }
    }
    fun image(actor: Long,id: String,page: Int): Pair<String,ByteArray> {
        get(actor,id)
        return db.query("SELECT mime_type,image_data FROM study_draft_image WHERE draft_id=? AND page_number=?",
            {rs,_ -> rs.getString(1) to rs.getBytes(2)},id,page).firstOrNull()
            ?: throw StudyFailure(StudyFailureKind.NOT_FOUND,"Página no encontrada")
    }
    fun confirm(actor: Long,id: String,pages: List<TranscribedPage>): AnalysisView {
        val draft = get(actor,id)
        if (pages.size != draft.pages.size || pages.withIndex().any { it.value.number!=it.index+1 || it.value.text.trim().length !in 1..12000 })
            bad("Revisá el orden y el texto de cada página (1 a 12000 caracteres)")
        // El retorno previo hace idempotente una confirmación ya completada.
        draft.analysisId?.let { store.findOne(it,actor).let { previous ->
            if (previous.status==AnalysisStatus.COMPLETED) return previous
        } }
        return budget.execute(actor) {
            val pending = checkNotNull(tx.execute {
                db.queryForObject("SELECT id FROM study_draft WHERE id=? AND owner_id=? FOR UPDATE",String::class.java,id,actor)
                val current = get(actor,id)
                current.analysisId?.let {
                    val previous = store.findOne(it,actor)
                    if (previous.status!=AnalysisStatus.FAILED)
                        throw StudyFailure(StudyFailureKind.CONFLICT,"Consultá el análisis ya iniciado")
                }
                val snapshot = topics.findByCourse(current.courseId,actor).map { TopicSnapshot(it.id,it.name) }
                val started = store.begin(current.courseId,actor,current.title,snapshot)
                db.update("UPDATE study_draft SET pages_json=?,analysis_id=? WHERE id=?",json.writeValueAsString(pages),started.id,id)
                started
            })
            try {
                val output = gateway.analyzeText(pages,pending.topics)
                checkNotNull(tx.execute {
                    val completed = store.complete(pending.id,actor,output)
                    completed.noteId?.let { note ->
                        val images = pages.map { moviles.proyecto.notaviva_backend.entity.NoteImage(
                            url="/study-ai/drafts/$id/images/${it.number}",order=it.number,transcription=it.text) }
                        db.update("UPDATE note SET manually_edited=?,images_json=cast(? as json) WHERE id=?",
                            pages!=draft.pages,json.writeValueAsString(images),note)
                    }
                    completed
                })
            } catch(e: Exception) { runCatching { store.fail(pending.id,actor) }; throw e }
        }
    }
    private fun bad(message: String): Nothing = throw StudyFailure(StudyFailureKind.BAD_INPUT,message)
}
