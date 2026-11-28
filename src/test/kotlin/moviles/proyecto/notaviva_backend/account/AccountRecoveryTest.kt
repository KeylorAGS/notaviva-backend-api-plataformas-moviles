package moviles.proyecto.notaviva_backend.account

import moviles.proyecto.notaviva_backend.entity.User
import moviles.proyecto.notaviva_backend.repository.UserRepository
import moviles.proyecto.notaviva_backend.security.DatabaseJwtAuthenticationConverter
import moviles.proyecto.notaviva_backend.exception.InputException
import jakarta.persistence.EntityManager
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.core.OAuth2AuthenticationException
import org.springframework.transaction.annotation.Transactional
import java.security.MessageDigest
import java.util.UUID
import kotlin.test.*

/** Códigos de 6 dígitos: un solo uso, límite de intentos e invalidación de sesiones previas. */
@SpringBootTest
@Transactional
class AccountRecoveryTest {
    @Autowired lateinit var users:UserRepository
    @Autowired lateinit var service:AccountSecurityService
    @Autowired lateinit var converter:DatabaseJwtAuthenticationConverter
    @Autowired lateinit var encoder:PasswordEncoder
    @Autowired lateinit var db:JdbcTemplate
    @Autowired lateinit var em:EntityManager

    private fun sha(text:String)=MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString(""){"%02x".format(it)}

    /** Inserta un desafío ya enviado con el código indicado, como lo haría request(). */
    private fun challenge(userId:Long,code:String,purpose:String="RESET"){
        val id=UUID.randomUUID().toString()
        db.update("INSERT INTO account_challenge(id,user_id,token_hash,purpose,expires_at,dispatched) VALUES(?,?,?,?,now()+interval '15 minutes',true)",
            id,userId,sha("$id:$code"),purpose)
    }

    @Test fun `reset consume codigo una vez e invalida sesiones previas`() {
        val email="nv22-${UUID.randomUUID()}@example.com"
        val u=users.saveAndFlush(User(email=email,password=checkNotNull(encoder.encode("Anterior123"))))
        challenge(u.id,"482913")
        val old=Jwt.withTokenValue("fixture").header("alg","HS256").subject(u.id.toString()).claim("cv",0L).build()
        assertNotNull(converter.convert(old))
        service.reset(email,"482913","Nueva123456")
        em.clear()
        val updated=users.findById(u.id).orElseThrow()
        assertEquals(1L,updated.credentialsVersion)
        assertTrue(encoder.matches("Nueva123456",updated.password))
        assertFailsWith<OAuth2AuthenticationException>{converter.convert(old)}
        assertFailsWith<InputException>{service.reset(email,"482913","Otra123456")}
    }

    @Test fun `cinco intentos fallidos agotan el codigo`() {
        val email="nv22b-${UUID.randomUUID()}@example.com"
        val u=users.saveAndFlush(User(email=email,password=checkNotNull(encoder.encode("Anterior123"))))
        challenge(u.id,"111111")
        repeat(5){assertFailsWith<InputException>{service.reset(email,"222222","Nueva123456")}}
        assertFailsWith<InputException>{service.reset(email,"111111","Nueva123456")}
    }

    @Test fun `codigo de otro usuario no sirve y formato invalido se rechaza`() {
        val a=users.saveAndFlush(User(email="nv22c-${UUID.randomUUID()}@example.com",password="x"))
        val b=users.saveAndFlush(User(email="nv22d-${UUID.randomUUID()}@example.com",password="x"))
        challenge(a.id,"333333","VERIFY")
        assertFailsWith<InputException>{service.verify(b.id,"333333")}
        assertFailsWith<InputException>{service.verify(a.id,"12ab56")}
        service.verify(a.id,"333333")
        assertEquals(true,service.status(a.id)["verified"])
    }
}
