package kr.ac.lecture.mobilegame.game.battle.combat

/** 소환 버튼 하나에 보여 줄 값입니다. */
data class SlotUi(val name: String, val cost: Int, val cooldownLeft: Int, val ready: Boolean)

/** 화면 위 Android View에 보낼 값입니다. 바뀔 때만 UI 스레드로 전달합니다. */
data class BattleUiSnapshot(
    val money: Int,
    val moneyMax: Int,
    val slots: List<SlotUi>,
    /** 1부터 셉니다. */
    val potLevel: Int,
    /** 다음 단계로 올리는 엽전. 더 못 올리면 null */
    val potUpgradeCost: Int?,
    val potReady: Boolean,
    /** 호통 충전 정도(0~100) */
    val shoutPercent: Int,
    val bossAppeared: Boolean,
    /** 연장전(적이 점점 강해지는 시간)에 들어섰는지 */
    val overtime: Boolean,
    val result: BattleResult,
)
