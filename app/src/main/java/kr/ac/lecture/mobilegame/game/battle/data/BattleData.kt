package kr.ac.lecture.mobilegame.game.battle.data

import kr.ac.lecture.mobilegame.game.battle.world.BattleConfig


/*
 * 유닛·규칙·스테이지 수치입니다. 값은 assets/battle/ 의 JSON 파일(units·rules·stages)에 있어 코드 수정 없이 고칠 수 있습니다.
 * 거리 값은 월드 단위(1600×900), 시간 값은 초입니다.
 */

/** 등급마다 한 번에 때리는 적 수가 정해져 있습니다(일반·에픽 1, 레어 2, 슈퍼레어 3, 울트라 슈퍼 레어 5). short는 좁은 칸에 쓰는 짧은 이름입니다. */
enum class Grade(val label: String, val maxTargets: Int, val short: String) {
    COMMON("일반", 1, "일반"),
    EPIC("에픽", 1, "에픽"),
    RARE("레어", 2, "레어"),
    SUPER_RARE("슈퍼레어", 3, "SR"),
    ULTRA_SUPER_RARE("울트라 슈퍼 레어", 5, "USR"),
}

/**
 * 그리는 방법입니다. image는 화면 아이콘에 쓰는 res/drawable-nodpi/unit_<image>·face_<image> 그림 이름,
 * height는 월드 단위 키, motion은 전투에서 그리는 걷기·공격 프레임입니다.
 */
data class UnitLook(
    val image: String,
    val height: Float,
    val motion: MotionSpec,
)

/**
 * 걷기·공격 프레임 묶음입니다. 그림은 res/drawable-nodpi/anim_<id>_walk_1~8, anim_<id>_attack_1~8 그림이고
 * 16장 모두 같은 크기(width×height 픽셀)·같은 위치에 오른쪽을 보고 서 있습니다.
 * groundV=발바닥 땅선 y(위에서부터), bodyHeight=걷기 1번의 머리 꼭대기~땅선 픽셀(이 값이 UnitLook.height가 됩니다),
 * frontU=앞발 끝 x(유닛 front 위치). 공격 1번은 대기 자세, 5번에 들어가는 순간이 타격입니다.
 */
data class MotionSpec(
    val id: String,
    val width: Float,
    val height: Float,
    val groundV: Float,
    val frontU: Float,
    val bodyHeight: Float,
    val walkSecondsPerFrame: Float,
)

/** 전장에 나오는 유닛 한 종류의 능력치입니다(강화·진화가 반영된 값). */
data class UnitStats(
    val id: String,
    val name: String,
    val maxHp: Int,
    val damageMin: Int,
    val damageMax: Int,
    val maxTargets: Int,
    val walkSpeed: Float,
    /** 앞면에서 이 거리 안에 상대가 들어오면 멈춰서 공격합니다. */
    val stopReach: Float,
    /** 타격 순간 앞면에서 이 거리 안의 상대가 맞습니다. */
    val hitReach: Float,
    /** 체력이 이 횟수만큼 같은 간격으로 깎일 때마다 뒤로 밀려납니다. */
    val knockbacks: Int,
    /** 공격을 시작하고 실제로 맞히기까지 걸리는 시간 */
    val attackHitTime: Float,
    /** 공격 동작 전체 길이 */
    val attackDuration: Float,
    /** 공격이 끝나고 다음 공격까지 쉬는 시간 */
    val attackCooldown: Float,
    val cost: Int = 0,
    val summonCooldown: Float = 0f,
    val look: UnitLook,
    val boss: Boolean = false,
)

/** 진화 단계 하나. cost는 이 단계의 소환 엽전입니다(진화할수록 비싸짐). */
data class UnitForm(val name: String, val look: UnitLook, val cost: Int)

/** units.json 의 아군 한 종류. 능력치는 1레벨·1단계 기준입니다. */
data class AllyDef(
    val id: String,
    val grade: Grade,
    /** "start"=처음부터, 스테이지 id=그 스테이지 첫 클리어 때 해금, null=메밀묵 뽑기 */
    val unlock: String?,
    val base: UnitStats,
    val forms: List<UnitForm>,
)

/** 엽전 항아리 한 단계. upgradeCost는 다음 단계로 올리는 엽전이며 마지막 단계는 0입니다. */
data class PotLevel(val moneyPerSecond: Float, val moneyMax: Int, val upgradeCost: Int)

/**
 * 적 소환 시간표 한 줄입니다. 시작 조건이 맞은 뒤 start초에 group명을 내보내고, every가 0보다 크면 그 간격으로 되풀이합니다.
 * limit이 0보다 크면 총 횟수를 제한합니다. baseHpBelow가 1보다 작으면 저승 문 체력 비율이 그 값 이하가 된 순간부터 시간을 잽니다.
 */
data class Wave(
    val enemyId: String,
    val start: Float,
    val every: Float = 0f,
    val group: Int = 1,
    val limit: Int = 0,
    val baseHpBelow: Float = 1f,
)

/** 스테이지 하나. 체력·거리·보상은 stages.json에 적지 않고 [Difficulty] 공식으로 순번에 따라 계산합니다. */
data class StageData(
    val id: String,
    val zoneId: Int,
    val name: String,
    /** 전체 스테이지에서 0부터 센 순번 */
    val index: Int,
    /** 구역의 마지막(보스) 스테이지인지 */
    val boss: Boolean,
    val enemyBaseHp: Int,
    /** 장승 앞면에서 저승 문 앞면까지 거리(월드 단위). 어려운 스테이지일수록 멀어 유닛이 오래 걸어야 합니다. */
    val length: Float,
    /** 클리어할 때마다 받는 경험치 */
    val xp: Int,
    /** 첫 클리어 때만 받는 메밀묵 */
    val buckwheat: Int,
    val waves: List<Wave>,
)

/** 구역 하나와 그 안의 스테이지들 */
data class Zone(val id: Int, val name: String, val stages: List<StageData>)

/**
 * 난이도 기준 공식입니다. i는 스테이지 순번(0부터)이며, 값은 모두 「1번째 판 값 × 성장률^i」 꼴입니다.
 * 적 능력치는 units.json의 적 기본값(1번째 판 기준)에 [enemyGrowth]^i를 곱하고,
 * 내 전력이 그 판의 예상 전력보다 세거나 약하면 그 비율의 [follow]제곱만큼 적과 저승 문을 더 세게/약하게 합니다.
 */
data class Difficulty(
    val baseHp: Int,
    val baseHpGrowth: Float,
    val enemyGrowth: Float,
    val length: Float,
    val lengthStep: Float,
    val xp: Int,
    val xpGrowth: Float,
    val buckwheat: Int,
    val buckwheatPerZone: Int,
    val bossBuckwheat: Int,
    val bossBuckwheatPerZone: Int,
    /** i번째 판에서 예상하는 내 전력(편성 평균 강화 배율) = 1 + expectedPowerStep × i */
    val expectedPowerStep: Float,
    /** 0이면 내 전력과 상관없이 고정, 1이면 내 전력에 정비례해 적이 강해집니다. */
    val follow: Float,
    val followMin: Float,
    val followMax: Float,
    /** 전장에 동시에 있을 수 있는 적 수 = enemyCap + enemyCapPerZone × (구역-1) */
    val enemyCap: Int,
    val enemyCapPerZone: Int,
    /** 이 시간(초)이 지나면 적 공격력과 새로 나오는 적의 체력이 1분마다 overtimeGrowth씩 늘어납니다. */
    val overtimeStart: Float,
    val overtimeGrowth: Float,
    /** 연장전에 동시 적 수 상한이 1분마다 늘어나는 수 */
    val overtimeCapPerMinute: Float,
)

/** 장승 호통: 충전 시간(초), 피해, 닿는 거리 */
data class ShoutRule(val chargeSeconds: Float, val damage: Int, val range: Float)

/** 도깨비 강화·진화 규칙 */
data class UnitLevelRule(
    val maxLevel: Int,
    /** 레벨이 1 오를 때마다 체력·공격력이 1레벨 값의 이 비율만큼 늘어납니다. */
    val growth: Float,
    val evolveLevel: Int,
    /** 진화할 때마다 체력·공격력 배율에 이 비율이 더해집니다(2단계 1+값, 3단계 1+값×2). */
    val evolveBonus: Float,
    val costBase: Map<Grade, Int>,
    val evolveCostTimes: Int,
)

/** 장승 강화 항목 하나(최대 단계, 비용, 단계마다 오르는 값) */
data class BaseUpgradeDef(val id: String, val name: String, val maxLevel: Int, val cost: Int, val costStep: Int, val step: Float)

/** 뽑기 비용, 등급별 확률, 중복일 때 받는 경험치 */
data class GachaRule(val cost: Int, val rates: Map<Grade, Float>, val duplicateXp: Map<Grade, Int>)

/** 미션의 한 단계: 목표값에 닿으면 보상을 받을 수 있습니다. */
data class MissionStep(val target: Int, val xp: Int, val buckwheat: Int)

/**
 * 미션 하나. steps를 앞에서부터 차례로 달성합니다. kind는 무엇을 세는지(wins·kills·upgrades·gacha·expeditions는 누적 횟수,
 * stages는 깬 스테이지 수, units는 가진 도깨비 수), name은 목표값이 들어갈 %d를 가진 문장입니다.
 */
data class MissionDef(val id: String, val kind: String, val name: String, val icon: String, val steps: List<MissionStep>)

/** 토벌: 보낼 수 있는 도깨비 수, 걸리는 시간, 도깨비 한 명당 경험치와 등급 배율, 메밀묵 1개가 나올 확률 */
data class ExpeditionRule(val slots: Int, val hours: Float, val xpPerUnit: Int, val gradeBonus: Map<Grade, Float>, val buckwheatChance: Float)

/** rules.json 전체 */
data class Rules(
    val allyBaseHp: Int,
    /** 한 번에 출격할 수 있는 도깨비 수(편성 칸 수) */
    val lineupSize: Int,
    val startBuckwheat: Int,
    val potCapStart: Int,
    val pot: List<PotLevel>,
    val shout: ShoutRule,
    val unitLevel: UnitLevelRule,
    val baseUpgrades: List<BaseUpgradeDef>,
    val gacha: GachaRule,
    val missions: List<MissionDef>,
    val expedition: ExpeditionRule,
    val difficulty: Difficulty,
)

/** 게임 전체 수치. id로 아군·적·스테이지를 찾고, 만들 때 JSON 값이 서로 맞는지 확인합니다. */
class BattleData(
    val allies: List<AllyDef>,
    val enemies: Map<String, UnitStats>,
    val rules: Rules,
    val zones: List<Zone>,
) {
    val stages: List<StageData> = zones.flatMap { it.stages }
    private val allyById = allies.associateBy { it.id }
    private val stageById = stages.associateBy { it.id }

    init {
        require(rules.pot.isNotEmpty()) { "엽전 항아리 단계가 비어 있습니다" }
        require(stages.isNotEmpty()) { "스테이지가 없습니다" }
        allies.forEach { require(it.forms.isNotEmpty()) { "${it.id}: forms가 비어 있습니다" } }
        stages.forEach { require(it.length >= BattleConfig.DEFAULT_LENGTH) { "${it.id}: length는 ${BattleConfig.DEFAULT_LENGTH} 이상이어야 합니다" } }
        stages.forEach { stage -> stage.waves.forEach { require(it.enemyId in enemies) { "${stage.id}: 없는 적 id ${it.enemyId}" } } }
        allies.forEach { ally -> ally.unlock?.let { require(it == "start" || it in stageById) { "${ally.id}: 없는 해금 스테이지 $it" } } }
    }

    fun ally(id: String) = allyById[id] ?: error("없는 아군 id: $id")
    fun stage(id: String) = stageById[id] ?: error("없는 스테이지 id: $id")
    fun enemy(id: String) = enemies[id] ?: error("없는 적 id: $id")
}
