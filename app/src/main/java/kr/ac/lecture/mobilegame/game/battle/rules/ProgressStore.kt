package kr.ac.lecture.mobilegame.game.battle.rules

import android.content.Context
import android.util.Log

/** 진행 상황을 SharedPreferences에 JSON 한 줄로 저장합니다. */
class ProgressStore(context: Context, private val rules: ProgressRules) {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun load(): PlayerProgress {
        val text = preferences.getString(KEY, null) ?: return rules.newProgress()
        return try {
            val saved = PlayerProgress.fromJson(text)
            // 데이터 파일에서 빠진 유닛은 버리고, 처음부터 주는 유닛이 새로 생겼으면 넣어 줍니다.
            val known = rules.data.allies.associateBy { it.id }
            val starters = rules.newProgress().units
            val expedition = saved.expedition?.takeIf { sent -> sent.units.isNotEmpty() && sent.units.all { it in known } }
            rules.normalize(saved.copy(units = starters + saved.units.filterKeys { it in known }, expedition = expedition))
        } catch (error: Exception) {
            Log.w(TAG, "저장된 진행 상황을 읽지 못해 새로 시작합니다", error)
            rules.newProgress()
        }
    }

    fun save(progress: PlayerProgress) {
        preferences.edit().putString(KEY, progress.toJson()).apply()
    }

    fun reset() = preferences.edit().remove(KEY).apply()

    companion object {
        private const val TAG = "ProgressStore"
        private const val PREFERENCES_NAME = "dokkaebi_battle"
        private const val KEY = "progress"
    }
}
