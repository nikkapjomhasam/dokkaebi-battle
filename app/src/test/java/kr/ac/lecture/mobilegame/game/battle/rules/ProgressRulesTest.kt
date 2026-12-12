package kr.ac.lecture.mobilegame.game.battle.rules

import kr.ac.lecture.mobilegame.game.battle.TestData
import kr.ac.lecture.mobilegame.game.battle.data.Grade
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ProgressRulesTest {
    private val data = TestData.data
    private val rules = ProgressRules(data)

    @Test
    fun newPlayerHasStarterAndFirstStageOnly() {
        val progress = rules.newProgress()
        assertEquals(setOf("kkoma"), progress.units.keys)
        assertTrue(rules.isStageOpen(progress, "1-1"))
        assertFalse(rules.isStageOpen(progress, "1-2"))
    }

    @Test
    fun firstClearGivesBuckwheatAndUnitOnlyOnce() {
        val (first, reward) = rules.applyVictory(rules.newProgress(), "1-1")
        assertTrue(reward.firstClear)
        assertEquals(listOf("sotlid"), reward.newUnits.map { it.id })
        assertTrue("sotlid" in first.units)
        assertTrue(rules.isStageOpen(first, "1-2"))

        val (second, again) = rules.applyVictory(first, "1-1")
        assertFalse(again.firstClear)
        assertEquals(0, again.buckwheat)
        assertEquals(first.buckwheat, second.buckwheat)
        assertEquals(first.xp + data.stage("1-1").xp, second.xp)
    }

    @Test
    fun levelUpAndEvolveSpendXpAndRaiseStats() {
        var progress = rules.newProgress().copy(xp = 1_000_000)
        val kkoma = data.ally("kkoma")
        val before = rules.battleStats(kkoma, progress.units.getValue("kkoma"))
        assertNull("진화 레벨 전에는 진화할 수 없습니다", rules.evolve(progress, "kkoma"))
        repeat(data.rules.unitLevel.evolveLevel - 1) { progress = rules.levelUp(progress, "kkoma")!! }
        assertNull("진화 레벨에 닿으면 진화하기 전에는 더 강화할 수 없습니다", rules.levelUp(progress, "kkoma"))
        progress = rules.evolve(progress, "kkoma")!!
        val owned = progress.units.getValue("kkoma")
        assertEquals(1, owned.form)
        val after = rules.battleStats(kkoma, owned)
        assertTrue(after.maxHp > before.maxHp)
        assertEquals(kkoma.forms[1].name, after.name)
        assertTrue(progress.xp < 1_000_000)

        assertNull("3단계는 2단계 진화 레벨의 두 배가 되어야 합니다", rules.evolve(progress, "kkoma"))
        repeat(data.rules.unitLevel.evolveLevel) { progress = rules.levelUp(progress, "kkoma")!! }
        progress = rules.evolve(progress, "kkoma")!!
        assertEquals(2, progress.units.getValue("kkoma").form)
        assertEquals(kkoma.forms[2].name, rules.battleStats(kkoma, progress.units.getValue("kkoma")).name)
        assertNull("마지막 단계 다음은 없습니다", rules.evolve(progress, "kkoma"))
    }

    @Test
    fun levelUpFailsWithoutXp() {
        assertNull(rules.levelUp(rules.newProgress(), "kkoma"))
    }

    @Test
    fun baseUpgradeAppliesToBattleSetup() {
        var progress = rules.newProgress().copy(xp = 100_000)
        val hpBefore = rules.setup(progress, "1-1").allyBaseHp
        progress = rules.upgradeBase(progress, "base_hp")!!
        progress = rules.upgradeBase(progress, "start_money")!!
        val setup = rules.setup(progress, "1-1")
        assertTrue(setup.allyBaseHp > hpBefore)
        assertTrue(setup.startMoney > 0)
    }

    @Test
    fun shoutRangeUpgradeReachesFarther() {
        var progress = rules.newProgress().copy(xp = 100_000)
        val before = rules.setup(progress, "1-1").shout
        progress = rules.upgradeBase(progress, "shout_range")!!
        val after = rules.setup(progress, "1-1").shout
        assertTrue(after.range > before.range)
        assertEquals(before.chargeSeconds, after.chargeSeconds)
    }

    @Test
    fun gachaRatesSumToOneAndSkipEmptyGrades() {
        val rates = rules.gachaRates()
        assertEquals(1f, rates.values.sum(), 0.001f)
        assertTrue(Grade.SUPER_RARE in rates)
        assertTrue(rules.gachaPool().none { it.grade == Grade.COMMON })
    }

    @Test
    fun gachaGivesNewUnitThenXpForDuplicate() {
        var progress = rules.newProgress().copy(buckwheat = 100_000)
        val random = Random(7)
        val seen = mutableSetOf<String>()
        repeat(60) {
            val (next, result) = rules.roll(progress, random)!!
            if (result.unit.id in seen) assertTrue(result.duplicateXp > 0) else assertEquals(0, result.duplicateXp)
            seen += result.unit.id
            progress = next
        }
        assertTrue(progress.units.keys.containsAll(seen))
    }

    @Test
    fun progressSurvivesJsonRoundTrip() {
        val (progress, _) = rules.applyVictory(rules.newProgress().copy(xp = 123), "1-1")
        val restored = PlayerProgress.fromJson(progress.toJson())
        assertEquals(progress, restored)
    }

    @Test
    fun placeInLineupSwapsInsertsAndReplaces() {
        val all = data.allies.map { it.id }
        val size = data.rules.lineupSize
        var progress = rules.newProgress().copy(units = all.associateWith { OwnedUnit() }, lineup = all.take(3))
        progress = rules.placeInLineup(progress, all[0], 2)!!
        assertEquals("편성 안에서는 자리를 바꿉니다", listOf(all[2], all[1], all[0]), progress.lineup)
        progress = rules.placeInLineup(progress, all[5], 1)!!
        assertEquals("자리가 남으면 그 칸에 끼워 넣습니다", listOf(all[2], all[5], all[1], all[0]), progress.lineup)
        progress = rules.placeInLineup(progress, all[2], size - 1)!!
        assertEquals("빈칸에 놓으면 맨 뒤로 갑니다", all[2], progress.lineup.last())
        val full = progress.copy(lineup = all.take(size))
        val replaced = rules.placeInLineup(full, all[size], 0)!!
        assertEquals("꽉 찼으면 그 칸의 도깨비와 교체합니다", listOf(all[size]) + all.subList(1, size), replaced.lineup)
        assertNull(rules.placeInLineup(full, all[0], 0))
        assertNull(rules.placeInLineup(full, "none", 0))
    }

    @Test
    fun lineupLimitsDeckAndKeepsOrder() {
        val size = data.rules.lineupSize
        val all = data.allies.map { it.id }
        var progress = rules.newProgress().copy(units = all.associateWith { OwnedUnit() })
        assertEquals(listOf("kkoma"), progress.lineup)

        all.drop(1).forEach { id -> rules.toggleLineup(progress, id)?.let { progress = it } }
        assertEquals("칸 수를 넘게 넣을 수 없습니다", all.take(size), progress.lineup)
        assertEquals(all.take(size), rules.deck(progress).map { it.id })

        progress = rules.toggleLineup(progress, "kkoma")!!
        assertEquals("뺀 자리는 뒤가 당겨집니다", all.drop(1).take(size - 1), progress.lineup)
        progress = rules.toggleLineup(progress, "kkoma")!!
        assertEquals("다시 넣으면 맨 뒤로 갑니다", "kkoma", progress.lineup.last())

        val single = rules.newProgress()
        assertNull("마지막 한 명은 뺄 수 없습니다", rules.toggleLineup(single, "kkoma"))
        assertNull("없는 도깨비는 넣을 수 없습니다", rules.toggleLineup(single, "king"))
    }

    @Test
    fun oldSaveWithoutLineupGetsFilledAndNewUnitsStayOut() {
        val all = data.allies.map { it.id }
        val old = PlayerProgress.fromJson(rules.newProgress().copy(units = all.associateWith { OwnedUnit() }, lineup = emptyList()).toJson())
        assertEquals(all.take(data.rules.lineupSize), rules.normalize(old).lineup)

        val (cleared, _) = rules.applyVictory(rules.newProgress(), "1-1")
        assertEquals("새로 합류한 도깨비는 편성에 자동으로 들어가지 않습니다", listOf("kkoma"), cleared.lineup)
        assertEquals(true, "sotlid" in cleared.units)
        assertEquals(cleared.lineup, PlayerProgress.fromJson(cleared.toJson()).lineup)
    }

    @Test
    fun tenRollsSpendTenTimesAndNeedEnoughBuckwheat() {
        val cost = data.rules.gacha.cost
        assertNull(rules.rollMany(rules.newProgress().copy(buckwheat = cost * 10 - 1), 10, Random(3)))
        val (next, results) = rules.rollMany(rules.newProgress().copy(buckwheat = cost * 10), 10, Random(3))!!
        assertEquals(10, results.size)
        assertEquals(0, next.buckwheat)
        assertTrue(results.all { it.unit.unlock == null })
        assertTrue("새로 얻은 도깨비는 모두 가진 목록에 들어갑니다", results.filter { it.duplicateXp == 0 }.all { it.unit.id in next.units })
    }

    @Test
    fun summonCostRisesWithEvolution() {
        val kkoma = data.ally("kkoma")
        assertEquals(listOf(50, 100, 150), (0..2).map { rules.battleStats(kkoma, OwnedUnit(level = 20, form = it)).cost })
        data.allies.forEach { ally ->
            val costs = ally.forms.indices.map { rules.battleStats(ally, OwnedUnit(form = it)).cost }
            assertTrue("${ally.id}: 진화할수록 소환 엽전이 올라야 합니다", costs.zipWithNext().all { (a, b) -> b > a })
            assertTrue("${ally.id}: 장승 강화 없이 올릴 수 있는 엽전 항아리 최대치로도 마지막 단계를 불러야 합니다", costs.last() <= data.rules.pot[data.rules.potCapStart - 1].moneyMax)
        }
    }

    @Test
    fun missionsCountProgressAndPayEachStepOnce() {
        val wins = data.rules.missions.first { it.id == "wins" }
        var progress = rules.newProgress()
        assertNull("목표에 닿기 전에는 받을 수 없습니다", rules.claimMission(progress, "wins"))
        progress = rules.applyVictory(progress, "1-1", kills = 7).first
        assertEquals(1, progress.stat(ProgressRules.STAT_WINS))
        assertEquals(7, progress.stat(ProgressRules.STAT_KILLS))
        val before = progress
        progress = rules.claimMission(progress, "wins")!!
        assertEquals(before.xp + wins.steps[0].xp, progress.xp)
        assertEquals(before.buckwheat + wins.steps[0].buckwheat, progress.buckwheat)
        assertEquals("다음 단계로 넘어갑니다", wins.steps[1], rules.missionState(progress, wins).step)
        assertNull("같은 단계를 두 번 받을 수 없습니다", rules.claimMission(progress, "wins"))
        val saved = PlayerProgress.fromJson(progress.toJson())
        assertEquals(progress.stats, saved.stats)
        assertEquals(progress.missionSteps, saved.missionSteps)

        progress = rules.levelUp(progress.copy(xp = 100000), "kkoma")!!
        assertEquals(1, progress.stat(ProgressRules.STAT_UPGRADES))
        progress = rules.roll(progress.copy(buckwheat = 1000), Random(1))!!.first
        assertEquals(1, progress.stat(ProgressRules.STAT_GACHA))
        var all = progress.copy(stats = data.rules.missions.associate { it.kind to 1_000_000 }, missionSteps = emptyMap())
        for (mission in data.rules.missions.filter { it.kind != "stages" && it.kind != "units" }) {
            repeat(mission.steps.size) { all = rules.claimMission(all, mission.id)!! }
            assertNull("${mission.id}: 모든 단계를 받으면 끝입니다", rules.missionState(all, mission).step)
        }
    }

    @Test
    fun expeditionPaysAfterTheHoursAndOnlyOnce() {
        val rule = data.rules.expedition
        val start = 1_000L
        val end = start + (rule.hours * 3_600_000f).toLong()
        val progress = rules.newProgress()
        assertNull("아무도 안 보내면 출발할 수 없습니다", rules.startExpedition(progress, emptyList(), start))
        assertNull("없는 도깨비는 보낼 수 없습니다", rules.startExpedition(progress, listOf("king"), start))
        val sent = rules.startExpedition(progress, listOf("kkoma"), start)!!
        assertNull("이미 나가 있으면 또 보낼 수 없습니다", rules.startExpedition(sent, listOf("kkoma"), start))
        assertNull("시간이 되기 전에는 받을 수 없습니다", rules.collectExpedition(sent, end - 1, Random(1)))
        assertEquals(sent.expedition, PlayerProgress.fromJson(sent.toJson()).expedition)
        val onServer = rules.startExpedition(progress, listOf("kkoma"), start, onServer = true)!!
        assertTrue(PlayerProgress.fromJson(onServer.toJson()).expedition!!.onServer)

        val (back, reward) = rules.collectExpedition(sent, end, Random(1))!!
        assertEquals(rule.xpPerUnit, reward.xp)
        assertTrue(reward.buckwheat in 0..1)
        assertEquals(progress.xp + reward.xp, back.xp)
        assertEquals(progress.buckwheat + reward.buckwheat, back.buckwheat)
        assertNull(back.expedition)
        assertEquals(1, back.stat(ProgressRules.STAT_EXPEDITIONS))
        assertNull("한 번만 받습니다", rules.collectExpedition(back, end, Random(1)))

        val strong = progress.copy(units = progress.units + ("kkoma" to OwnedUnit(level = 6)))
        assertTrue("강화한 도깨비는 더 많이 벌어 옵니다", rules.expeditionXp(strong, listOf("kkoma")) > reward.xp)
        val lucky = (0 until 200).sumOf { rules.collectExpedition(sent, end, Random(it))!!.second.buckwheat }
        assertTrue("메밀묵은 가끔만 나옵니다: $lucky", lucky in 20..110)
    }
}
