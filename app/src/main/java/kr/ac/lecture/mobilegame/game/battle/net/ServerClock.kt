package kr.ac.lecture.mobilegame.game.battle.net

import android.os.SystemClock

/**
 * 서버 시계. 서버 시간을 한 번 받아 두면 그 뒤로는 기기가 켜진 뒤 흐른 시간([SystemClock.elapsedRealtime])을 더해 계산하므로
 * 기기 날짜·시간을 바꿔도 달라지지 않습니다.
 */
object ServerClock {
    /** 서버 시간(ms) - 기기가 켜진 뒤 흐른 시간(ms). 아직 못 받았으면 null */
    @Volatile
    private var offset: Long? = null
    private val waiting = mutableListOf<(Boolean) -> Unit>()

    /** 지금 서버 시간(ms). 서버 시간을 아직 못 받았으면 null */
    fun now(): Long? = offset?.let { it + SystemClock.elapsedRealtime() }

    /** 서버 시간을 받아 옵니다. 끝나면 화면 스레드에서 성공 여부를 알려 줍니다. 받는 중에 또 부르면 같은 요청에 묶입니다. */
    fun sync(onDone: (Boolean) -> Unit = {}) {
        val first = waiting.isEmpty()
        waiting += onDone
        if (!first) return
        GameServer.call({ fetch() }) { fetched ->
            if (fetched != null) offset = fetched
            val callbacks = waiting.toList()
            waiting.clear()
            callbacks.forEach { it(fetched != null) }
        }
    }

    /** 요청을 보낸 때와 답을 받은 때의 가운데를 서버 시간과 맞춥니다. */
    private fun fetch(): Long? {
        val sent = SystemClock.elapsedRealtime()
        val body = GameServer.request("/time") ?: return null
        val received = SystemClock.elapsedRealtime()
        return parse(body)?.let { it - (sent + received) / 2 }
    }

    /** 서버 답 {"now": 초.밀리초} 에서 시간(ms)을 꺼냅니다. 형식이 다르면 null */
    fun parse(body: String): Long? = runCatching {
        val seconds = org.json.JSONObject(body).getDouble("now")
        if (seconds > 0) (seconds * 1000).toLong() else null
    }.getOrNull()
}
