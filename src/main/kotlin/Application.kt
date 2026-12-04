import auth.configureAuth
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.cors.routing.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.slf4j.LoggerFactory
import routes.*
import service.EmailService
import service.InactivityJob
import service.StorageService

fun Application.module() {
    install(ContentNegotiation) {
        json()
    }

    install(CORS) {
        allowMethod(HttpMethod.Get)
        allowMethod(HttpMethod.Post)
        allowMethod(HttpMethod.Put)
        allowMethod(HttpMethod.Delete)
        allowHeader(HttpHeaders.ContentType)
        allowHeader(HttpHeaders.Authorization)
        anyHost()
    }

    configureAuth()
    configureDatabase()

    val storage = try {
        val config = environment.config
        StorageService(
            endpoint = config.property("storage.endpoint").getString(),
            accessKey = config.property("storage.accessKey").getString(),
            secretKey = config.property("storage.secretKey").getString(),
            region = config.property("storage.region").getString(),
            bucket = config.property("storage.bucket").getString(),
        )
    } catch (e: Exception) {
        LoggerFactory.getLogger("Application").info("Storage not configured, file uploads disabled: {}", e.message)
        null
    }

    val emailService = try {
        val config = environment.config
        EmailService(
            apiKey = config.property("resend.apiKey").getString(),
            fromAddress = config.property("resend.fromAddress").getString(),
            baseUrl = config.property("app.baseUrl").getString(),
        )
    } catch (e: Exception) {
        LoggerFactory.getLogger("Application").info("Email not configured, password reset emails disabled: {}", e.message)
        null
    }

    if (emailService != null) {
        val log = LoggerFactory.getLogger("InactivityJob")
        launch {
            delay(60_000L) // Wait 1 minute after startup
            while (true) {
                try {
                    InactivityJob.sendWarnings(emailService)
                    InactivityJob.deleteInactive()
                } catch (e: Exception) {
                    log.error("Inactivity job failed", e)
                }
                delay(24 * 60 * 60 * 1000L) // Daily
            }
        }
    }

    routing {
        get("/health") {
            call.respondText("OK")
        }
        authRoutes(emailService)
        setupRoutes()

        authenticate("auth-jwt") {
            meRoutes()
            userRoutes()
            choristRoutes()
            concertRoutes(storage)
            concertChoristRoutes()
            concertSongRoutes()
            songRoutes(storage)
            songbookRoutes(storage)
            formationRoutes()
            songFormationRoutes()
            voiceGroupRoutes()
            permissionRoutes()
        }
    }
}
