package kr.ac.lecture.mobilegame.game.battle.sim

import kr.ac.lecture.mobilegame.game.battle.combat.BattleResult
import kr.ac.lecture.mobilegame.game.battle.TestData
import kr.ac.lecture.mobilegame.game.battle.rules.OwnedUnit
import kr.ac.lecture.mobilegame.game.battle.rules.ProgressRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/**
 * 자동 플레이어로 전체 스테이지를 돌려 밸런스 보고서(build/reports/balance.md)를 남깁니다.
 * 수치를 바꾼 뒤 `./gradlew testDebugUnitTest --tests '*BalanceReportTest*'` 로 다시 확인합니다.
 */
class BalanceReportTest {
    private val data = TestData.data
    private val seeds = listOf(1, 2, 3, 4, 5)

    @Test
    fun campaignReport() {
        val runs = seeds.map { seed -> CampaignSimulator(data, seed).let { it to it.run() } }
        val report = StringBuilder("# 밸런스 시뮬레이션\n\n자동 플레이어 ${seeds.size}명이 처음부터 순서대로 도전한 결과(시도=그 판 도전 횟수, 반복=앞 판 다시 돌기 횟수).\n\n")
        report.append("| 스테이지 | ").append(seeds.joinToString(" | ") { "#$it 시도/반복 · 승리 초" }).append(" | 평균 레벨 | 보유 |\n")
        report.append("|---|").append(seeds.joinToString("") { "---|" }).append("---|---|\n")
        for (stage in data.stages) {
            val logs = runs.map { (_, logs) -> logs.firstOrNull { it.stageId == stage.id } }
            if (logs.all { it == null }) break
            report.append("| ${stage.id} | ")
            report.append(logs.joinToString(" | ") { log ->
                when {
                    log == null -> "-"
                    log.cleared -> "${log.attempts}/${log.grinds} · ${log.winSeconds?.toInt()}"
                    else -> "실패(최저 문 체력 ${(log.bestEnemyBaseLeft * 100).toInt()}%)"
                }
            })
            val any = logs.filterNotNull()
            report.append(" | ${String.format(Locale.ROOT, "%.1f", any.map { it.avgLevel }.average())} | ${any.maxOf { it.owned }} |\n")
        }
        val timeouts = runs.sumOf { (sim, _) -> sim.battles.count { it.timeout } }
        val total = runs.sumOf { (sim, _) -> sim.battles.size }
        report.append("\n전체 전투 $total 판, 제한 시간(10분) 초과 $timeouts 판.\n")
        runs.flatMap { (sim, _) -> sim.battles.filter { it.timeout } }.groupBy { it.stageId }.forEach { (id, list) ->
            report.append("- $id 시간 초과 ${list.size}판: 장승 평균 ${(list.map { it.allyBaseLeft }.average() * 100).toInt()}%, 저승 문 평균 ${(list.map { it.enemyBaseLeft }.average() * 100).toInt()}%, " +
                "끝날 때 아군 ${list.map { it.alliesAlive }}·적 ${list.map { it.enemiesAlive }}, 아군 맨 앞 ${list.map { it.allyFront.toInt() }}·적 맨 앞 ${list.map { it.enemyFront.toInt() }}\n")
        }
        report.append(allUnlockedReport())

        // 여러 수치를 비교할 때 쓰는 한 줄 요약: 씨앗별 (도달한 판, 총 시도)와 승리 평균 초
        val summary = runs.joinToString(" ") { (_, logs) -> "${logs.last { it.cleared }.stageId}/${logs.sumOf { it.attempts }}" } +
            " avgWin=" + runs.flatMap { (_, logs) -> logs.mapNotNull { it.winSeconds } }.average().toInt()
        File("build/reports").mkdirs()
        File("build/reports/balance_summary.txt").writeText(summary)
        File("build/reports/balance.md").writeText(report.toString())
        println(report)
        val last = data.stages.last().id
        val zone1 = data.zones.first().stages.map { it.id }
        for ((_, logs) in runs) {
            assertTrue("자동 플레이어가 마지막 판까지 깨야 합니다: $summary", logs.any { it.stageId == last && it.cleared })
            assertTrue("1구역은 다시 돌기 없이 깨야 합니다: $summary", logs.filter { it.stageId in zone1 }.all { it.grinds == 0 })
        }
    }

    /** 모든 도깨비를 최고 레벨·최종 진화로 가진 사람이 각 판을 깨는 데 걸리는 시간(너무 쉽거나 못 깨는 판 찾기용). */
    private fun allUnlockedReport(): String {
        val rules = ProgressRules(data)
        val sim = CampaignSimulator(data, 99)
        val max = rules.newProgress().let { p ->
            p.copy(
                units = data.allies.associate { it.id to OwnedUnit(data.rules.unitLevel.maxLevel, it.forms.lastIndex) },
                baseLevels = data.rules.baseUpgrades.associate { it.id to it.maxLevel },
                lineup = CampaignSimulator.pickLineup(data, data.allies.map { it.id }),
            )
        }
        val rows = data.stages.joinToString("\n") { stage ->
            val run = sim.battle(max, stage.id)
            "| ${stage.id} | ${if (run.result == BattleResult.VICTORY) "승리" else if (run.timeout) "시간 초과" else "패배"} | ${run.seconds.toInt()} | ${(run.allyBaseLeft * 100).toInt()}% |"
        }
        return "\n## 전부 최대로 키운 경우\n\n| 스테이지 | 결과 | 초 | 남은 장승 체력 |\n|---|---|---|---|\n$rows\n"
    }

    @Test
    fun maxedPlayerClearsEveryStage() {
        val rules = ProgressRules(data)
        val sim = CampaignSimulator(data, 7)
        val max = rules.newProgress().copy(
            units = data.allies.associate { it.id to OwnedUnit(data.rules.unitLevel.maxLevel, it.forms.lastIndex) },
            baseLevels = data.rules.baseUpgrades.associate { it.id to it.maxLevel },
            lineup = CampaignSimulator.pickLineup(data, data.allies.map { it.id }),
        )
        val failed = data.stages.map { sim.battle(max, it.id) }.filter { it.result != BattleResult.VICTORY }.map { it.stageId }
        assertEquals("전부 키우면 모든 판을 깰 수 있어야 합니다", emptyList<String>(), failed)
    }
}
