package moviles.proyecto.notaviva_backend.mapper

import moviles.proyecto.notaviva_backend.entity.Role
import moviles.proyecto.notaviva_backend.entity.User
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AuthMapperTest {

    private val mapper = AuthMapper()

    @Test
    fun `toResponse copia los campos y aplana roles a nombres`() {
        val user = User(
            id = 7, email = "ana@una.cr", password = "hash-secreto",
            firstName = "Ana", lastName = "Mora", avatarUrl = "http://img/a.png",
            roles = mutableSetOf(Role(id = 1, name = "STUDENT"), Role(id = 2, name = "ADMIN"))
        )

        val dto = mapper.toResponse(user)

        assertEquals(7, dto.id)
        assertEquals("ana@una.cr", dto.email)
        assertEquals("Ana", dto.firstName)
        assertEquals("Mora", dto.lastName)
        assertEquals("http://img/a.png", dto.avatarUrl)
        assertEquals(setOf("STUDENT", "ADMIN"), dto.roles.toSet())
    }

    @Test
    fun `toResponse con avatar nulo y sin roles`() {
        val dto = mapper.toResponse(User(id = 1, email = "a@b.c", firstName = "A", lastName = "B", avatarUrl = null))
        assertNull(dto.avatarUrl)
        assertEquals(emptyList(), dto.roles)
    }
}
