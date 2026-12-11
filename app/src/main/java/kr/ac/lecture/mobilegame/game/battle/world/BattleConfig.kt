package kr.ac.lecture.mobilegame.game.battle.world

/**
 * 전장 배치 값입니다. 월드 단위는 16:9 화면 1600×900 기준이며 y는 위쪽이 +입니다.
 * 유닛·스테이지 수치는 assets/battle/ 의 JSON에 있습니다.
 */
object BattleConfig {
    const val WORLD_WIDTH = 1600f
    const val WORLD_HEIGHT = 900f
    const val GROUND_Y = 270f

    /** 장승 앞면(유닛이 닿는 면)의 x 위치. 전장 왼쪽 끝(0)에서 이만큼 떨어져 있습니다. */
    const val ALLY_BASE_FRONT = 170f
    /** 저승 문 앞면 뒤로 남기는 전장 폭. 전장 오른쪽 끝 = 저승 문 앞면 + 이 값 */
    const val BASE_MARGIN = 170f
    /** stages.json 에 length가 없을 때 두 기지 앞면 사이 거리. 이때 전장 폭이 화면 폭(1600)과 같습니다. */
    const val DEFAULT_LENGTH = WORLD_WIDTH - ALLY_BASE_FRONT - BASE_MARGIN

    /** 한 무리로 나오는 적 사이 간격 */
    const val GROUP_SPACING = 40f

    /** 장승 호통 연출 시간 */
    const val SHOUT_EFFECT_SECONDS = 0.6f
}
