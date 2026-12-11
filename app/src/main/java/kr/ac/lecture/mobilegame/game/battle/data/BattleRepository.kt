package kr.ac.lecture.mobilegame.game.battle.data

import android.content.Context

/** assets/battle/ 의 JSON을 한 번만 읽어 앱 전체에서 같이 씁니다. */
object BattleRepository {
    @Volatile
    private var cached: BattleData? = null

    fun data(context: Context): BattleData = cached ?: synchronized(this) {
        cached ?: load(context.applicationContext).also { cached = it }
    }

    private fun load(context: Context): BattleData {
        fun read(name: String) = context.assets.open("battle/$name").bufferedReader().use { it.readText() }
        return BattleDataParser.parse(read("units.json"), read("rules.json"), read("stages.json"))
    }

    /** units.json 의 image 이름을 res/drawable-nodpi/unit_<image> 그림 리소스 번호로 바꿉니다. */
    fun imageId(context: Context, image: String): Int = drawableId(context, "unit_$image")

    /** 이름으로 drawable 리소스 번호를 찾습니다. 데이터 파일에 적힌 이름으로 그림을 고를 때 씁니다. */
    @Suppress("DiscouragedApi")
    fun drawableId(context: Context, name: String): Int =
        context.resources.getIdentifier(name, "drawable", context.packageName).also { check(it != 0) { "그림이 없습니다: $name" } }
}
