# NotaViva — Backend API

API REST de NotaViva, una plataforma de apoyo al estudio: cursos y temas, análisis de apuntes con IA (Gemini), refuerzos, notificaciones y cuentas con autenticación JWT. Es el servidor de la app Android de NotaViva (repositorio `notaviva-android-app-plataformas-moviles`).

> **Proyecto académico** — Curso **EIF411 Diseño y Programación de Plataformas Móviles** (Universidad Nacional de Costa Rica, UNA).

## Tecnologías
Kotlin · Spring Boot (Web MVC, Data JPA, Validation, Security + OAuth2 Resource Server/JWT) · PostgreSQL · Google Gemini · Docker · GitHub Actions · despliegue en Render con base de datos en Neon.

## Documentación técnica

### Requisitos
JDK 17 y PostgreSQL 18 para desarrollo; usar el Gradle wrapper del repositorio.
Bases separadas: notaviva_lab6 y notaviva_lab6_test. Las pruebas crean/eliminan sus tablas: usar únicamente _test.

### Configuración local
Definir en la misma terminal JAVA_HOME y DB_URL, DB_USER, DB_PASSWORD.
Ejemplo de DB_URL: jdbc:postgresql://localhost:5432/notaviva_lab6.
Definir JWT_SECRET_BASE64 (al menos 32 bytes aleatorios codificados en Base64), JWT_ISSUER,
JWT_AUDIENCE, JWT_TTL_SECONDS, GEMINI_API_KEY y GEMINI_MODEL.
Las contraseñas y claves son privadas; no guardarlas en Git ni en los archivos properties.
No se cargan archivos .env automáticamente.

```powershell
.\gradlew.bat --no-daemon bootRun --args="--spring.profiles.active=dev"
```

### Pruebas
Definir TEST_DB_URL, TEST_DB_USER, TEST_DB_PASSWORD para notaviva_lab6_test y ejecutar:

```powershell
.\gradlew.bat --no-daemon test bootJar
```
Consultar build/reports/tests/test/index.html.

### API
POST /auth/register crea el perfil STUDENT; POST /auth/login devuelve accessToken, tokenType, expiresIn y user.
Los endpoints privados requieren Authorization: Bearer JWT. Nunca se acepta userId como identidad enviada por el cliente.
Cursos: /courses, /courses/progress, /courses/{id}, /courses/{id}/topics. Temas: /topics/{id}.
IA: POST /study-ai/courses/{id}/analyses con multipart title + images (1–3 PNG/JPEG, 2 MiB por imagen).
El análisis es síncrono y responde 201 al completar; configurar timeout de cliente mayor a 100 segundos.
GET /study-ai/analyses/{id} recupera el resultado privado. Refuerzos: POST /study-ai/analyses/{id}/reinforcements.
Errores uniformes: status, code, message, error (alias), path, fieldErrors, timestamp.

### Cloud
Render ejecuta Docker y Neon guarda PostgreSQL. HTTPS público: https://notaviva-backend.onrender.com.
Perfil cloud, secretos por variables de Render y DDL_AUTO=validate después de preparar el esquema.
NV-13 exige aplicar database/migrations/NV13_nullable_analysis_note.sql antes de desplegar.
GET /health verifica vida del proceso; /ready comprueba BD y presencia de configuración IA, no llama a Gemini.
Un UP no garantiza disponibilidad ni cuota real del proveedor.

### Estructura y alcance
controller/dto/mapper/exception adaptan HTTP; service aplica negocio; repository/entity persisten datos;
security valida JWT; studyai integra análisis y refuerzo; ops contiene disponibilidad y guard cloud.
No se renombran tablas existentes por estética. open-in-view continúa habilitado por compatibilidad.
Los modelos de quiz, notificaciones y matrícula requieren sus flujos del proyecto final.
La app Android se integra en NV-14/15. Cámara, historial móvil y biometría corresponden a rondas posteriores.
El manifest.json anterior corresponde al paquete NV-11, no representa el repositorio completo.
Para este paquete consultar MANIFIESTO_NV-13.json.

## Variables de entorno
Ver las plantillas sin secretos en `config/*.env.example` (`local`, `cloud`, `jwt`). **Nunca** subas valores reales: `DB_PASSWORD`, `JWT_SECRET_BASE64` y `GEMINI_API_KEY` se definen únicamente en tu entorno local o en el panel de Render.

## Autor
Dave Navarro Madrigal
Keilor Vargas Segura
Keneth Jara Herrera
