package cn.edu.gzus.qingke.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal suspend inline fun <T> activeRequest(block: () -> T): Result<T> {
    val result = requestResult(block)
    currentCoroutineContext().ensureActive()
    return result
}

// Cancellation is control flow, not a network failure or a fallback result.
internal inline fun <T> requestResult(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (error: Throwable) {
    Result.failure(error)
}

/** 执行尽力而为的清理/探测调用：不吞 CancellationException，且无冗余 Result 返回值警告。 */
internal inline fun ignoreRequestFailure(block: () -> Unit) {
    try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Throwable) {
        // best-effort
    }
}

/** UI-owned requests: only the newest search for each key may publish a result. */
internal class LatestRequests(private val scope: CoroutineScope) {
    private val lock = Any()
    private val jobs = mutableMapOf<String, Job>()

    fun launch(key: String, block: suspend () -> Unit) {
        val previous = platformSynchronized(lock) { jobs.remove(key) }
        previous?.cancel()
        val job = scope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) { block() }
        platformSynchronized(lock) { jobs[key] = job }
        job.invokeOnCompletion {
            platformSynchronized(lock) { if (jobs[key] === job) jobs.remove(key) }
        }
        job.start()
    }

    fun cancel(key: String) {
        val target = platformSynchronized(lock) { jobs.remove(key) }
        target?.cancel()
    }

    fun cancelAll() {
        val pending = platformSynchronized(lock) {
            val copy = jobs.values.toList()
            jobs.clear()
            copy
        }
        pending.forEach { it.cancel() }
    }
}

internal fun AppSnapshot.withInterruptedCoursePicks(): AppSnapshot {
    if (settings.coursePickQueue.none { it.status == "running" }) return this
    return copy(settings = settings.copy(coursePickQueue = settings.coursePickQueue.map {
        if (it.status == "running") it.copy(status = "fail", message = "上次提交已中断，请先核对教务已选结果") else it
    }))
}

internal data class SessionStamp(
    val generation: Long,
    val schoolId: String,
    val loginChannel: String,
    val studentId: String,
    val loggedIn: Boolean,
    val custom: CustomJwxt,
)

internal fun AppSnapshot.sessionStamp(generation: Long): SessionStamp = SessionStamp(
    generation, settings.schoolId, settings.gzusLoginChannel,
    session.studentId, session.loggedIn, settings.customJwxt,
)
