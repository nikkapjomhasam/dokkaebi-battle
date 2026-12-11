package kr.ac.lecture.mobilegame.game.battle

import kr.ac.lecture.mobilegame.game.battle.data.BattleData
import kr.ac.lecture.mobilegame.game.battle.data.BattleDataParser
import java.io.File

/** 앱과 같은 assets/battle/ JSON을 읽습니다. 단위 테스트는 app 모듈 폴더에서 실행됩니다. */
object TestData {
    val data: BattleData by lazy {
        fun read(name: String) = File("src/main/assets/battle/$name").readText()
        BattleDataParser.parse(read("units.json"), read("rules.json"), read("stages.json"))
    }
}
