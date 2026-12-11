package kr.ac.lecture.mobilegame.game.battle

import kr.ac.lecture.mobilegame.game.battle.combat.Battle
import kr.ac.lecture.mobilegame.game.battle.combat.BattleUiSnapshot
import kr.ac.lecture.mobilegame.game.battle.world.BattleEvent
import kr.ac.lecture.mobilegame.foundation.graphics.Renderer2D
import kr.ac.lecture.mobilegame.foundation.scene.Scene
import kr.ac.lecture.mobilegame.game.battle.render.BattlePainter

/** 전투 계산과 그리기를 연결하고, 화면 위 버튼·글자에 필요한 값이 바뀌거나 전장에서 일이 생기면 알려 줍니다. */
class BattleScene(
    private val battle: Battle,
    private val painter: BattlePainter,
    private val isPaused: () -> Boolean = { false },
    private val onEvent: (BattleEvent) -> Unit = {},
    private val onUiChanged: (BattleUiSnapshot) -> Unit,
) : Scene {
    private var lastUi: BattleUiSnapshot? = null
    override fun onEnter() = notifyUi()

    override fun update(deltaTime: Float) {
        if (!isPaused()) battle.update(deltaTime)
        // 버튼으로 생긴 사건(소환 등)도 여기서 함께 넘깁니다.
        battle.drainEvents(onEvent)
        notifyUi()
    }

    override fun resize(width: Int, height: Int) = painter.resize(width, height)

    override fun draw(renderer: Renderer2D) = painter.draw(renderer, battle)

    private fun notifyUi() {
        val snapshot = battle.uiSnapshot()
        if (snapshot != lastUi) {
            lastUi = snapshot
            onUiChanged(snapshot)
        }
    }
}
