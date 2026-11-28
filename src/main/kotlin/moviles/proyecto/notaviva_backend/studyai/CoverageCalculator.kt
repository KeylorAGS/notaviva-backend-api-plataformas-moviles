package moviles.proyecto.notaviva_backend.studyai

/** Calcula cobertura acumulada por temas únicos, nunca por nota de un quiz. */
object CoverageCalculator {
    /** @return Porcentaje entero de temas cubiertos; ignora IDs ajenos al temario. */
    fun percentage(topicIds: Set<Long>, coveredIds: Collection<Long>): Int {
        if (topicIds.isEmpty()) return 0
        return coveredIds.toSet().count { it in topicIds } * 100 / topicIds.size
    }
}
