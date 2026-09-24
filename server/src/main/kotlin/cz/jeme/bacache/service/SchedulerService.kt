package cz.jeme.bacache.service

import io.ktor.server.application.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration

class SchedulerService(
    private val application: Application
) : Service {
    fun runTask(runAfter: Duration = Duration.ZERO, block: suspend () -> Unit): Job {
        return application.launch(Dispatchers.IO) {
            delay(runAfter)
            block()
        }
    }

    fun runTaskTimer(runAfter: Duration = Duration.ZERO, runEvery: Duration, block: suspend () -> Unit): Job {
        return application.launch(Dispatchers.IO) {
            delay(runAfter)
            while (true) {
                block()
                delay(runEvery)
            }
        }
    }
}
