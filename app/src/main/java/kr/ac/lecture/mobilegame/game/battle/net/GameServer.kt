package kr.ac.lecture.mobilegame.game.battle.net

import android.os.Handler
import android.os.Looper
import kr.ac.lecture.mobilegame.BuildConfig
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/**
 * 게임 서버와 주고받는 공통 부분입니다.
 * 서버 주소는 보안 때문에 코드와 저장소에 적지 않고, local.properties의 dokkaebi.server 값을 빌드할 때 읽어 옵니다([BuildConfig.SERVER_URL]).
 * 값이 없으면 모든 요청이 실패한 것으로 칩니다.
 */
internal object GameServer {
    private const val TIMEOUT_MS = 5000
    private val main by lazy { Handler(Looper.getMainLooper()) }

    /** work를 다른 스레드에서 돌리고 결과(실패하면 null)를 화면 스레드에서 넘깁니다. */
    fun <T> call(work: () -> T?, onDone: (T?) -> Unit) {
        thread(name = "game-server") {
            val result = runCatching(work).getOrNull()
            main.post { onDone(result) }
        }
    }

    /** path로 요청을 보내고 답 글을 돌려줍니다. json을 주면 POST로 보냅니다. 연결이 안 되거나 200이 아니면 null */
    fun request(path: String, json: String? = null): String? {
        if (BuildConfig.SERVER_URL.isEmpty()) return null
        val connection = URL(BuildConfig.SERVER_URL + path).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.useCaches = false
            if (json != null) {
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(json.toByteArray()) }
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
