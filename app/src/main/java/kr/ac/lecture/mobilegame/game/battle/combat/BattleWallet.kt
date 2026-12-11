package kr.ac.lecture.mobilegame.game.battle.combat

/** 엽전: 시간에 따라 차오르는 돈, 엽전 항아리 단계, 소환 칸마다 남은 재소환 시간 */
internal class BattleWallet(private val setup: BattleSetup) {
    var money = 0f
        private set
    /** 0부터 셉니다. */
    var potIndex = 0
        private set
    val slotCooldowns = FloatArray(setup.deck.size)
    private val pot get() = setup.pot[potIndex]
    val moneyMax get() = pot.moneyMax

    init {
        reset()
    }

    fun reset() {
        potIndex = 0
        money = setup.startMoney.coerceAtMost(pot.moneyMax).toFloat()
        slotCooldowns.fill(0f)
    }

    fun update(dt: Float) {
        money = (money + pot.moneyPerSecond * setup.moneyRateMultiplier * dt).coerceAtMost(pot.moneyMax.toFloat())
        for (i in slotCooldowns.indices) slotCooldowns[i] = (slotCooldowns[i] - dt).coerceAtLeast(0f)
    }

    fun canSummon(slot: Int) = slotCooldowns[slot] <= 0f && money >= setup.deck[slot].cost

    fun paySummon(slot: Int) {
        money -= setup.deck[slot].cost
        slotCooldowns[slot] = setup.deck[slot].summonCooldown
    }

    /** 다음 단계로 올릴 수 있는 엽전. 최대 단계(장승 강화로 정한 한도 포함)면 null */
    fun potUpgradeCost(): Int? = if (potIndex + 1 >= setup.potCap.coerceAtMost(setup.pot.size)) null else pot.upgradeCost

    fun upgradePot(): Boolean {
        val cost = potUpgradeCost() ?: return false
        if (money < cost) return false
        money -= cost
        potIndex++
        return true
    }
}
