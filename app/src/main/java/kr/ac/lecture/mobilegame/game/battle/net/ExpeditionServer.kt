package kr.ac.lecture.mobilegame.game.battle.net

import android.content.Context
import org.json.JSONObject
import java.util.UUID

/**
 * 토벌 시간을 서버에 맡깁니다. 서버는 설치마다 하나씩 만든 고유 ID별로 출발 시각을 서버 시계로 적어 두고,
 * 보상을 받을 때 그 시각에서 토벌 시간이 지났는지 확인합니다.
 */
object ExpeditionServer {
    /** 보상 확인 결과. ok=시간이 다 됨, now=서버 시간, startedAt=서버에 적힌 출발 시각(기록이 없으면 null) */
    class Check(val ok: Boolean, val now: Long, val startedAt: Long?)

    /** 토벌 출발을 서버에 적고 서버가 적은 출발 시각을 받습니다. 서버에 닿지 못하면 null */
    fun start(context: Context, onDone: (Long?) -> Unit) {
        val body = JSONObject().put("id", installId(context)).toString()
        GameServer.call({ GameServer.request("/expedition/start", body)?.let(::parseStart) }, onDone)
    }

    /** 토벌 시간(hours)이 지났는지 서버에 묻습니다. 지났으면 서버 기록은 지워집니다. 서버에 닿지 못하면 null */
    fun collect(context: Context, hours: Float, onDone: (Check?) -> Unit) {
        val body = JSONObject().put("id", installId(context)).put("hours", hours.toDouble()).toString()
        GameServer.call({ GameServer.request("/expedition/collect", body)?.let(::parseCheck) }, onDone)
    }

    fun parseStart(body: String): Long? = runCatching { JSONObject(body).getLong("startedAt") }.getOrNull()

    fun parseCheck(body: String): Check? = runCatching {
        val json = JSONObject(body)
        Check(json.getBoolean("ok"), json.getLong("now"), if (json.isNull("startedAt")) null else json.getLong("startedAt"))
    }.getOrNull()

    /** 이 설치의 고유 ID. 처음 부를 때 만들어 기기에 저장합니다. */
    private fun installId(context: Context): String {
        val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
        return preferences.getString(KEY_ID, null) ?: UUID.randomUUID().toString().also { preferences.edit().putString(KEY_ID, it).apply() }
    }

    private const val PREFERENCES_NAME = "dokkaebi_install"
    private const val KEY_ID = "id"
}
