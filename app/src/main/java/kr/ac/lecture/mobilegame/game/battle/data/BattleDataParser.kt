package kr.ac.lecture.mobilegame.game.battle.data

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.pow
import kotlin.math.roundToInt

/** assets/battle/ 의 JSON 문자열을 읽어 [BattleData]로 바꿉니다. */
object BattleDataParser {
    fun parse(unitsJson: String, rulesJson: String, stagesJson: String): BattleData {
        val units = JSONObject(unitsJson)
        val rules = rules(JSONObject(rulesJson))
        return BattleData(
            allies = units.getJSONArray("allies").objects().map(::ally),
            enemies = units.getJSONArray("enemies").objects().map(::enemy).associateBy { it.id },
            rules = rules,
            zones = zones(JSONObject(stagesJson).getJSONArray("zones"), rules.difficulty),
        )
    }

    private fun ally(json: JSONObject): AllyDef {
        val grade = Grade.valueOf(json.getString("grade"))
        val baseCost = json.optInt("cost", 0)
        // 단계별 cost가 없으면 유닛의 cost를 그대로 씁니다.
        val forms = json.getJSONArray("forms").objects().map { UnitForm(it.getString("name"), look(it), it.optInt("cost", baseCost)) }
        return AllyDef(
            id = json.getString("id"),
            grade = grade,
            unlock = if (json.has("unlock")) json.getString("unlock") else null,
            base = stats(json, forms.first().name, grade.maxTargets, forms.first().look, boss = false),
            forms = forms,
        )
    }

    private fun enemy(json: JSONObject) = stats(json, json.getString("name"), json.optInt("targets", 1), look(json), json.optBoolean("boss", false))

    private fun look(json: JSONObject) = UnitLook(
        image = json.getString("image"),
        height = json.float("height"),
        motion = motion(json.getJSONObject("motion")),
    )

    private fun motion(json: JSONObject) = MotionSpec(
        id = json.getString("id"),
        width = json.float("width"),
        height = json.float("height"),
        groundV = json.float("groundV"),
        frontU = json.float("frontU"),
        bodyHeight = json.float("bodyHeight"),
        walkSecondsPerFrame = json.optDouble("walkSecondsPerFrame", 0.16).toFloat(),
    )

    private fun stats(json: JSONObject, name: String, targets: Int, look: UnitLook, boss: Boolean): UnitStats {
        val damage = json.getJSONArray("damage")
        return UnitStats(
            id = json.getString("id"),
            name = name,
            maxHp = json.getInt("hp"),
            damageMin = damage.getInt(0),
            damageMax = damage.getInt(1),
            maxTargets = targets,
            walkSpeed = json.float("speed"),
            stopReach = json.float("stopReach"),
            hitReach = json.float("hitReach"),
            knockbacks = json.getInt("knockbacks"),
            attackHitTime = json.float("hitTime"),
            attackDuration = json.float("attackTime"),
            attackCooldown = json.float("attackCooldown"),
            cost = json.optInt("cost", 0),
            summonCooldown = json.optDouble("summonCooldown", 0.0).toFloat(),
            look = look,
            boss = boss,
        )
    }

    private fun rules(json: JSONObject): Rules {
        val pot = json.getJSONObject("pot")
        val shout = json.getJSONObject("shout")
        val level = json.getJSONObject("unitLevel")
        val gacha = json.getJSONObject("gacha")
        val difficulty = json.getJSONObject("difficulty")
        val expedition = json.getJSONObject("expedition")
        return Rules(
            allyBaseHp = json.getInt("allyBaseHp"),
            lineupSize = json.optInt("lineupSize", 10).coerceAtLeast(1),
            startBuckwheat = json.optInt("startBuckwheat", 0),
            potCapStart = pot.getInt("capStart"),
            pot = pot.getJSONArray("levels").objects().map {
                PotLevel(it.float("perSecond"), it.getInt("max"), it.optInt("upgradeCost", 0))
            },
            shout = ShoutRule(shout.float("chargeSeconds"), shout.getInt("damage"), shout.float("range")),
            unitLevel = UnitLevelRule(
                maxLevel = level.getInt("maxLevel"),
                growth = level.float("growth"),
                evolveLevel = level.getInt("evolveLevel"),
                evolveBonus = level.float("evolveBonus"),
                costBase = level.getJSONObject("costBase").gradeMap { getInt(it) },
                evolveCostTimes = level.getInt("evolveCostTimes"),
            ),
            baseUpgrades = json.getJSONArray("baseUpgrades").objects().map {
                BaseUpgradeDef(it.getString("id"), it.getString("name"), it.getInt("maxLevel"), it.getInt("cost"), it.getInt("costStep"), it.float("step"))
            },
            gacha = GachaRule(
                cost = gacha.getInt("cost"),
                rates = gacha.getJSONObject("rates").gradeMap { getDouble(it).toFloat() },
                duplicateXp = gacha.getJSONObject("duplicateXp").gradeMap { getInt(it) },
            ),
            missions = json.getJSONArray("missions").objects().map { mission ->
                MissionDef(
                    id = mission.getString("id"),
                    kind = mission.getString("kind"),
                    name = mission.getString("name"),
                    icon = mission.getString("icon"),
                    steps = mission.getJSONArray("steps").objects().map { MissionStep(it.getInt("target"), it.getInt("xp"), it.getInt("buckwheat")) },
                )
            },
            expedition = ExpeditionRule(
                slots = expedition.getInt("slots"),
                hours = expedition.float("hours"),
                xpPerUnit = expedition.getInt("xpPerUnit"),
                gradeBonus = expedition.getJSONObject("gradeBonus").gradeMap { getDouble(it).toFloat() },
                buckwheatChance = expedition.float("buckwheatChance"),
            ),
            difficulty = Difficulty(
                baseHp = difficulty.getInt("baseHp"),
                baseHpGrowth = difficulty.float("baseHpGrowth"),
                enemyGrowth = difficulty.float("enemyGrowth"),
                length = difficulty.float("length"),
                lengthStep = difficulty.float("lengthStep"),
                xp = difficulty.getInt("xp"),
                xpGrowth = difficulty.float("xpGrowth"),
                buckwheat = difficulty.getInt("buckwheat"),
                buckwheatPerZone = difficulty.getInt("buckwheatPerZone"),
                bossBuckwheat = difficulty.getInt("bossBuckwheat"),
                bossBuckwheatPerZone = difficulty.getInt("bossBuckwheatPerZone"),
                expectedPowerStep = difficulty.float("expectedPowerStep"),
                follow = difficulty.float("follow"),
                followMin = difficulty.float("followMin"),
                followMax = difficulty.float("followMax"),
                enemyCap = difficulty.getInt("enemyCap"),
                enemyCapPerZone = difficulty.getInt("enemyCapPerZone"),
                overtimeStart = difficulty.float("overtimeStart"),
                overtimeGrowth = difficulty.float("overtimeGrowth"),
                overtimeCapPerMinute = difficulty.float("overtimeCapPerMinute"),
            ),
        )
    }

    private fun zones(array: JSONArray, difficulty: Difficulty): List<Zone> {
        var index = 0
        return array.objects().mapIndexed { zoneOrder, json ->
            val zoneId = json.getInt("id")
            val stages = json.getJSONArray("stages").objects()
            Zone(zoneId, json.getString("name"), stages.mapIndexed { i, stage -> stage(stage, zoneId, zoneOrder, index++, i == stages.lastIndex, difficulty) })
        }
    }

    private fun stage(json: JSONObject, zoneId: Int, zoneOrder: Int, index: Int, boss: Boolean, d: Difficulty) = StageData(
        id = json.getString("id"),
        zoneId = zoneId,
        name = json.getString("name"),
        index = index,
        boss = boss,
        enemyBaseHp = (d.baseHp * d.baseHpGrowth.pow(index)).roundToInt(),
        length = d.length + d.lengthStep * index,
        xp = (d.xp * d.xpGrowth.pow(index)).roundToInt(),
        buckwheat = if (boss) d.bossBuckwheat + d.bossBuckwheatPerZone * zoneOrder else d.buckwheat + d.buckwheatPerZone * zoneOrder,
        waves = json.getJSONArray("waves").objects().map {
            Wave(
                enemyId = it.getString("enemy"),
                start = it.float("start"),
                every = it.optDouble("every", 0.0).toFloat(),
                group = it.optInt("group", 1),
                limit = it.optInt("limit", 0),
                baseHpBelow = it.optDouble("baseHpBelow", 1.0).toFloat(),
            )
        },
    )

    private fun <T> JSONObject.gradeMap(read: JSONObject.(String) -> T): Map<Grade, T> =
        Grade.entries.filter { has(it.name) }.associateWith { read(it.name) }

    private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
    private fun JSONObject.float(key: String) = getDouble(key).toFloat()
}
