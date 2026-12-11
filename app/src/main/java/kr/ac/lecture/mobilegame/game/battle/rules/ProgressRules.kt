package kr.ac.lecture.mobilegame.game.battle.rules

import kr.ac.lecture.mobilegame.game.battle.combat.BattleSetup
import kr.ac.lecture.mobilegame.game.battle.data.AllyDef
import kr.ac.lecture.mobilegame.game.battle.data.BaseUpgradeDef
import kr.ac.lecture.mobilegame.game.battle.data.BattleData
import kr.ac.lecture.mobilegame.game.battle.data.Grade
import kr.ac.lecture.mobilegame.game.battle.data.StageData
import kr.ac.lecture.mobilegame.game.battle.data.UnitStats
import org.json.JSONObject
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

/** 가진 도깨비 한 종류. form은 0=1단계, 1=2단계, 2=3단계입니다. */
data class OwnedUnit(val level: Int = 1, val form: Int = 0)

/** 기기에 저장하는 진행 상황입니다. lineup은 출격할 도깨비 id를 소환 버튼 순서대로 담습니다. */
data class PlayerProgress(
    val xp: Int,
    val buckwheat: Int,
    val cleared: Set<String>,
    val units: Map<String, OwnedUnit>,
    val baseLevels: Map<String, Int>,
    val lineup: List<String> = emptyList(),
) {
    fun baseLevel(id: String) = baseLevels[id] ?: 0

    fun toJson(): String = JSONObject().apply {
        put("version", 1)
        put("xp", xp)
        put("buckwheat", buckwheat)
        put("cleared", org.json.JSONArray(cleared.sorted()))
        put("units", JSONObject().apply { units.forEach { (id, unit) -> put(id, JSONObject().put("level", unit.level).put("form", unit.form)) } })
        put("baseLevels", JSONObject().apply { baseLevels.forEach { (id, level) -> put(id, level) } })
        put("lineup", org.json.JSONArray(lineup))
    }.toString()

    companion object {
        fun fromJson(text: String): PlayerProgress {
            val json = JSONObject(text)
            val cleared = json.getJSONArray("cleared")
            val units = json.getJSONObject("units")
            val bases = json.getJSONObject("baseLevels")
            // 편성이 생기기 전에 저장한 진행 상황에는 lineup이 없습니다. 비어 있으면 ProgressRules.normalize가 채웁니다.
            val lineup = json.optJSONArray("lineup")
            return PlayerProgress(
                xp = json.getInt("xp"),
                buckwheat = json.getInt("buckwheat"),
                cleared = (0 until cleared.length()).map { cleared.getString(it) }.toSet(),
                units = units.keys().asSequence().associateWith { units.getJSONObject(it).let { u -> OwnedUnit(u.getInt("level"), u.getInt("form")) } },
                baseLevels = bases.keys().asSequence().associateWith { bases.getInt(it) },
                lineup = lineup?.let { array -> (0 until array.length()).map { array.getString(it) } }.orEmpty(),
            )
        }
    }
}

/** 클리어 보상. 처음 깬 스테이지에서만 메밀묵과 새 도깨비가 나옵니다. */
data class VictoryReward(val xp: Int, val buckwheat: Int, val firstClear: Boolean, val newUnits: List<AllyDef>)

/** 뽑기 결과. 이미 가진 도깨비면 duplicateXp만큼 경험치로 바꿔 줍니다. */
data class GachaResult(val unit: AllyDef, val duplicateXp: Int)

/**
 * 강화·진화·장승 강화·뽑기·보상 규칙입니다. 진행 상황을 바꾸는 함수는 새 [PlayerProgress]를 돌려주고,
 * 조건이 안 맞으면 null을 돌려줍니다. Android를 쓰지 않아 단위 테스트로 확인할 수 있습니다.
 */
class ProgressRules(val data: BattleData) {
    private val rules get() = data.rules
    private val levelRule get() = rules.unitLevel

    fun newProgress(): PlayerProgress {
        val starters = data.allies.filter { it.unlock == "start" }
        return PlayerProgress(
            xp = 0,
            buckwheat = rules.startBuckwheat,
            cleared = emptySet(),
            units = starters.associate { it.id to OwnedUnit() },
            baseLevels = emptyMap(),
            lineup = starters.map { it.id }.take(rules.lineupSize),
        )
    }

    /**
     * 편성을 바로잡습니다: 없는 도깨비·중복을 빼고 칸 수에 맞춥니다.
     * 편성이 비어 있으면(예전 저장본) 가진 도깨비를 units.json 순서대로 칸 수만큼 넣습니다.
     */
    fun normalize(progress: PlayerProgress): PlayerProgress {
        val kept = progress.lineup.distinct().filter { it in progress.units }.take(rules.lineupSize)
        val lineup = kept.ifEmpty { data.allies.map { it.id }.filter { it in progress.units }.take(rules.lineupSize) }
        return if (lineup == progress.lineup) progress else progress.copy(lineup = lineup)
    }

    /** 편성에 빈칸이 있으면 새로 얻은 도깨비를 맨 뒤에 넣습니다. */
    private fun withJoined(progress: PlayerProgress, ids: List<String>): PlayerProgress {
        val room = rules.lineupSize - progress.lineup.size
        val joined = ids.filter { it !in progress.lineup }.take(room.coerceAtLeast(0))
        return if (joined.isEmpty()) progress else progress.copy(lineup = progress.lineup + joined)
    }

    /**
     * 편성에 있으면 빼고, 없으면 맨 뒤에 넣습니다.
     * 가진 적 없는 도깨비, 칸이 꽉 찼을 때 넣기, 마지막 한 명 빼기는 할 수 없어 null입니다.
     */
    fun toggleLineup(progress: PlayerProgress, allyId: String): PlayerProgress? = when {
        allyId in progress.lineup -> if (progress.lineup.size <= 1) null else progress.copy(lineup = progress.lineup - allyId)
        allyId !in progress.units || progress.lineup.size >= rules.lineupSize -> null
        else -> progress.copy(lineup = progress.lineup + allyId)
    }

    /** 첫 스테이지는 늘 열려 있고, 나머지는 바로 앞 스테이지를 깨야 열립니다. */
    fun isStageOpen(progress: PlayerProgress, stageId: String): Boolean {
        val index = data.stages.indexOfFirst { it.id == stageId }
        return index == 0 || (index > 0 && data.stages[index - 1].id in progress.cleared)
    }

    fun applyVictory(progress: PlayerProgress, stageId: String): Pair<PlayerProgress, VictoryReward> {
        val stage = data.stage(stageId)
        val first = stageId !in progress.cleared
        val newUnits = if (first) data.allies.filter { it.unlock == stageId && it.id !in progress.units } else emptyList()
        val buckwheat = if (first) stage.buckwheat else 0
        val next = withJoined(
            progress.copy(
                xp = progress.xp + stage.xp,
                buckwheat = progress.buckwheat + buckwheat,
                cleared = progress.cleared + stageId,
                units = progress.units + newUnits.associate { it.id to OwnedUnit() },
            ),
            newUnits.map { it.id },
        )
        return next to VictoryReward(stage.xp, buckwheat, first, newUnits)
    }

    fun levelUpCost(ally: AllyDef, owned: OwnedUnit): Int? =
        if (owned.level >= levelRule.maxLevel) null else (levelRule.costBase[ally.grade] ?: 0) * owned.level

    fun levelUp(progress: PlayerProgress, allyId: String): PlayerProgress? {
        val owned = progress.units[allyId] ?: return null
        val cost = levelUpCost(data.ally(allyId), owned) ?: return null
        if (progress.xp < cost) return null
        return progress.copy(xp = progress.xp - cost, units = progress.units + (allyId to owned.copy(level = owned.level + 1)))
    }

    /** 지금 단계에서 다음 단계로 진화하는 데 필요한 레벨입니다. 1→2단계는 evolveLevel, 2→3단계는 그 두 배입니다. */
    fun evolveLevelFor(owned: OwnedUnit): Int = levelRule.evolveLevel * (owned.form + 1)

    /** 다음 단계 그림이 있고 진화 레벨에 닿았으면 진화 비용, 아니면 null */
    fun evolveCost(ally: AllyDef, owned: OwnedUnit): Int? =
        if (owned.form + 1 >= ally.forms.size || owned.level < evolveLevelFor(owned)) null
        else (levelRule.costBase[ally.grade] ?: 0) * levelRule.evolveCostTimes

    fun evolve(progress: PlayerProgress, allyId: String): PlayerProgress? {
        val owned = progress.units[allyId] ?: return null
        val cost = evolveCost(data.ally(allyId), owned) ?: return null
        if (progress.xp < cost) return null
        return progress.copy(xp = progress.xp - cost, units = progress.units + (allyId to owned.copy(form = owned.form + 1)))
    }

    /** 레벨과 진화 단계를 반영한 전투 능력치입니다. 레벨은 체력·공격력만 올리고, 진화하면 그림과 소환 엽전(units.json forms[].cost)도 바뀝니다. */
    fun battleStats(ally: AllyDef, owned: OwnedUnit): UnitStats {
        val form = ally.forms[owned.form.coerceIn(0, ally.forms.lastIndex)]
        val multiplier = statMultiplier(owned)
        fun scale(value: Int) = (value * multiplier).roundToInt()
        return ally.base.copy(
            name = form.name,
            maxHp = scale(ally.base.maxHp),
            damageMin = scale(ally.base.damageMin),
            damageMax = scale(ally.base.damageMax),
            cost = form.cost,
            look = form.look,
        )
    }

    /** 레벨·진화로 체력·공격력이 1레벨 1단계의 몇 배가 됐는지 */
    fun statMultiplier(owned: OwnedUnit): Float =
        (1f + levelRule.growth * (owned.level - 1)) * (1f + levelRule.evolveBonus * owned.form.coerceAtLeast(0))

    /** 내 전력: 편성한 도깨비들의 평균 강화 배율. 아무것도 안 키웠으면 1입니다. */
    fun power(progress: PlayerProgress): Float {
        val lineup = normalize(progress).lineup.mapNotNull { progress.units[it] }
        return if (lineup.isEmpty()) 1f else lineup.map(::statMultiplier).average().toFloat()
    }

    /** 내 전력이 그 판 예상 전력보다 센 만큼 적을 강하게 하는 배율(follow제곱, 위아래 한도 있음) */
    fun followScale(progress: PlayerProgress, stage: StageData): Float {
        val d = rules.difficulty
        val expected = 1f + d.expectedPowerStep * stage.index
        return (power(progress) / expected).coerceIn(d.followMin, d.followMax).pow(d.follow)
    }

    /** 그 판에서 적 체력·공격력에 곱하는 배율 = 기준 성장 × 내 전력 보정 */
    fun enemyScale(progress: PlayerProgress, stage: StageData): Float = rules.difficulty.enemyGrowth.pow(stage.index) * followScale(progress, stage)

    private fun scaled(stats: UnitStats, scale: Float) = stats.copy(
        maxHp = (stats.maxHp * scale).roundToInt(),
        damageMin = (stats.damageMin * scale).roundToInt(),
        damageMax = (stats.damageMax * scale).roundToInt(),
    )

    fun baseUpgradeCost(def: BaseUpgradeDef, level: Int): Int? = if (level >= def.maxLevel) null else def.cost + def.costStep * level

    fun upgradeBase(progress: PlayerProgress, id: String): PlayerProgress? {
        val def = rules.baseUpgrades.firstOrNull { it.id == id } ?: return null
        val level = progress.baseLevel(id)
        val cost = baseUpgradeCost(def, level) ?: return null
        if (progress.xp < cost) return null
        return progress.copy(xp = progress.xp - cost, baseLevels = progress.baseLevels + (id to level + 1))
    }

    private fun baseEffect(progress: PlayerProgress, id: String): Float {
        val def = rules.baseUpgrades.firstOrNull { it.id == id } ?: return 0f
        return def.step * progress.baseLevel(id)
    }

    fun allyBaseHp(progress: PlayerProgress) = (rules.allyBaseHp * (1f + baseEffect(progress, "base_hp"))).roundToInt()
    fun moneyRateMultiplier(progress: PlayerProgress) = 1f + baseEffect(progress, "money_rate")
    fun startMoney(progress: PlayerProgress) = baseEffect(progress, "start_money").roundToInt()
    fun potCap(progress: PlayerProgress) = (rules.potCapStart + baseEffect(progress, "pot_cap").roundToInt()).coerceIn(1, rules.pot.size)
    fun shoutCharge(progress: PlayerProgress) = rules.shout.chargeSeconds * (1f - baseEffect(progress, "shout_charge")).coerceAtLeast(0.2f)

    /** 뽑기 대상(해금 조건이 없는 아군)이 있는 등급만 확률을 갖고, 합이 1이 되게 맞춥니다. */
    fun gachaRates(): Map<Grade, Float> {
        val pools = gachaPool().groupBy { it.grade }
        val raw = rules.gacha.rates.filter { (grade, rate) -> rate > 0f && !pools[grade].isNullOrEmpty() }
        val total = raw.values.sum()
        return if (total <= 0f) emptyMap() else raw.mapValues { it.value / total }
    }

    fun gachaPool() = data.allies.filter { it.unlock == null }

    fun roll(progress: PlayerProgress, random: Random): Pair<PlayerProgress, GachaResult>? {
        val cost = rules.gacha.cost
        val rates = gachaRates()
        if (progress.buckwheat < cost || rates.isEmpty()) return null
        var pick = random.nextFloat()
        val grade = rates.entries.firstOrNull { pick -= it.value; pick < 0f }?.key ?: rates.keys.last()
        val unit = gachaPool().filter { it.grade == grade }.random(random)
        val duplicateXp = if (unit.id in progress.units) rules.gacha.duplicateXp[grade] ?: 0 else 0
        val next = withJoined(
            progress.copy(
                buckwheat = progress.buckwheat - cost,
                xp = progress.xp + duplicateXp,
                units = if (duplicateXp > 0) progress.units else progress.units + (unit.id to OwnedUnit()),
            ),
            if (duplicateXp > 0) emptyList() else listOf(unit.id),
        )
        return next to GachaResult(unit, duplicateXp)
    }

    /** count번 연달아 뽑습니다. 메밀묵이 모자라면 아무것도 하지 않고 null입니다. */
    fun rollMany(progress: PlayerProgress, count: Int, random: Random): Pair<PlayerProgress, List<GachaResult>>? {
        if (count < 1 || progress.buckwheat < rules.gacha.cost * count || gachaRates().isEmpty()) return null
        var current = progress
        val results = List(count) { roll(current, random)!!.let { (next, result) -> current = next; result } }
        return current to results
    }

    /** 편성한 도깨비만 편성 순서대로 소환 버튼에 놓습니다. */
    fun deck(progress: PlayerProgress) = normalize(progress).lineup.map { id -> battleStats(data.ally(id), progress.units.getValue(id)) }

    fun setup(progress: PlayerProgress, stageId: String): BattleSetup {
        val stage = data.stage(stageId)
        val enemyScale = enemyScale(progress, stage)
        return BattleSetup(
            stage = stage.copy(enemyBaseHp = (stage.enemyBaseHp * followScale(progress, stage)).roundToInt()),
            enemies = data.enemies.mapValues { scaled(it.value, enemyScale) },
            deck = deck(progress),
            allyBaseHp = allyBaseHp(progress),
            pot = rules.pot,
            potCap = potCap(progress),
            moneyRateMultiplier = moneyRateMultiplier(progress),
            startMoney = startMoney(progress),
            shout = rules.shout.copy(chargeSeconds = shoutCharge(progress)),
            enemyCap = rules.difficulty.enemyCap + rules.difficulty.enemyCapPerZone * data.zones.indexOfFirst { it.id == stage.zoneId },
            overtimeStart = rules.difficulty.overtimeStart,
            overtimeGrowth = rules.difficulty.overtimeGrowth,
            overtimeCapPerMinute = rules.difficulty.overtimeCapPerMinute,
        )
    }
}
