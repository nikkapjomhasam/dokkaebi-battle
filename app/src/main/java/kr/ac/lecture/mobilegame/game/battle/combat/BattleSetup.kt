package kr.ac.lecture.mobilegame.game.battle.combat

import kr.ac.lecture.mobilegame.game.battle.data.PotLevel
import kr.ac.lecture.mobilegame.game.battle.data.ShoutRule
import kr.ac.lecture.mobilegame.game.battle.data.StageData
import kr.ac.lecture.mobilegame.game.battle.data.UnitStats

/** 한 판을 시작할 때 진행 상황에서 계산해 넘기는 값입니다. */
data class BattleSetup(
    val stage: StageData,
    val enemies: Map<String, UnitStats>,
    val deck: List<UnitStats>,
    val allyBaseHp: Int,
    val pot: List<PotLevel>,
    val potCap: Int,
    val moneyRateMultiplier: Float,
    val startMoney: Int,
    val shout: ShoutRule,
    /** 전장에 동시에 있을 수 있는 적 수. 꽉 차면 다음 적은 자리가 날 때까지 기다립니다(보스 등장 줄은 예외). */
    val enemyCap: Int = Int.MAX_VALUE,
    /** 이 시간(초)이 지나면 적 공격력(전장에 있는 적 포함)과 새로 나오는 적의 체력이 1분마다 overtimeGrowth씩 늘어 버티기만 하는 판이 끝나게 합니다. */
    val overtimeStart: Float = Float.POSITIVE_INFINITY,
    val overtimeGrowth: Float = 0f,
    /** 연장전에는 동시 적 수 상한도 1분마다 이만큼 늘어 아군이 앞줄만 지키며 대치하는 판도 끝나게 합니다. */
    val overtimeCapPerMinute: Float = 0f,
)
