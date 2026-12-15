package cz.jeme.bacache.service

import io.ktor.server.application.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.slf4j.LoggerFactory
import kotlin.time.Duration

class SchedulerService(
    private val application: Application
) : Service {
    private val logger = LoggerFactory.getLogger(SchedulerService::class.java)

    private suspend fun runSafely(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.error("Scheduled task failed", e)
        }
    }

    fun runTask(runAfter: Duration = Duration.ZERO, block: suspend () -> Unit): Job {
        return application.launch(Dispatchers.IO) {
            delay(runAfter)
            runSafely(block)
        }
    }

    fun runTaskTimer(runAfter: Duration = Duration.ZERO, runEvery: Duration, block: suspend () -> Unit): Job {
        return application.launch(Dispatchers.IO) {
            delay(runAfter)
            while (true) {
                runSafely(block)
                delay(runEvery)
            }
        }
    }
}
