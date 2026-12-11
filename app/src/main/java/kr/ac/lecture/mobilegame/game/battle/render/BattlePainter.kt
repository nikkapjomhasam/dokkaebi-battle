package kr.ac.lecture.mobilegame.game.battle.render

import kr.ac.lecture.mobilegame.game.battle.combat.Battle
import kr.ac.lecture.mobilegame.game.battle.world.Base
import kr.ac.lecture.mobilegame.game.battle.world.BattleConfig
import kr.ac.lecture.mobilegame.game.battle.world.Fighter
import kr.ac.lecture.mobilegame.game.battle.world.FighterState
import kr.ac.lecture.mobilegame.game.battle.world.HitSpark
import kr.ac.lecture.mobilegame.game.battle.world.Side
import kr.ac.lecture.mobilegame.foundation.core.Vec2
import kr.ac.lecture.mobilegame.foundation.graphics.Color
import kr.ac.lecture.mobilegame.foundation.graphics.Renderer2D
import kr.ac.lecture.mobilegame.foundation.graphics.sprite.SpriteRegion
import kotlin.math.floor
import kotlin.math.sin

/**
 * 월드 단위(1600×900, y 위쪽 +)를 OpenGL 좌표(-1..1)로 바꿔 전장을 그립니다. 게임 규칙은 계산하지 않습니다.
 * 화면이 16:9보다 넓으면 양옆에 배경을 더 보여 주고, 좁으면 위쪽 하늘을 더 보여 줍니다.
 * 스테이지 거리가 길어 전장이 화면보다 넓으면 카메라를 좌우로 옮겨 일부만 보여 줍니다(처음엔 장승 쪽). [panByPixels]로 끌어서 옮깁니다.
 * [zoomBy]로 확대·축소합니다. 땅은 늘 화면 아래에 붙어 있고, 축소해서 생기는 빈 곳은 배경을 이어 붙여 채웁니다.
 * 유닛은 units.json motion의 걷기·공격 프레임으로 그리고, 울트라 슈퍼 레어는 [UnitEffects]가 이펙트를 덧그립니다.
 */
class BattlePainter(private val sprites: BattleSprites) {
    private val effects = UnitEffects(sprites)
    private var renderer: Renderer2D? = null
    private val fxDraw = FxDraw { region, x, y, width, height, color, rotation, additive, flipX ->
        renderer?.drawSprite(region, point(x, y), size(width, height), color, rotation, flipX, additive)
    }
    /** 이펙트가 일렁이는 시간(전투 경과 시간) */
    private var time = 0f

    // 매 그리기마다 새 객체를 만들지 않도록 위치·크기 벡터를 재사용합니다. Renderer2D는 호출 안에서만 읽습니다.
    private val center = Vec2()
    private val extent = Vec2()

    /** 확대하지 않았을 때 화면에 보이는 월드 크기. 가로 1600·세로 900 이상이며 화면 비율을 따릅니다. */
    private var baseViewWidth = BattleConfig.WORLD_WIDTH
    private var baseViewHeight = BattleConfig.WORLD_HEIGHT
    /** 확대 배율. 1보다 크면 확대, 작으면 축소입니다. */
    private var zoom = 1f
    /** 지금 화면에 보이는 월드 크기(기본 크기 ÷ 확대 배율) */
    private var viewWidth = BattleConfig.WORLD_WIDTH
    private var viewHeight = BattleConfig.WORLD_HEIGHT
    private var widthPixels = 1
    /** 화면 가운데에 오는 전장 x. 그릴 때마다 전장 안으로 맞춥니다. 0이면 맨 왼쪽(장승 쪽)부터 보여 줍니다. */
    private var cameraX = 0f

    /** 화면 크기가 바뀌면 보이는 범위를 다시 계산합니다. GL 스레드에서 부릅니다. */
    fun resize(widthPixels: Int, heightPixels: Int) {
        val aspect = widthPixels.toFloat() / heightPixels
        this.widthPixels = widthPixels.coerceAtLeast(1)
        baseViewWidth = maxOf(BattleConfig.WORLD_WIDTH, BattleConfig.WORLD_HEIGHT * aspect)
        baseViewHeight = baseViewWidth / aspect
        applyZoom()
    }

    private fun applyZoom() {
        viewWidth = baseViewWidth / zoom
        viewHeight = baseViewHeight / zoom
    }

    /** 두 손가락을 벌리거나 오므린 비율(factor)만큼 확대·축소합니다. 손가락 사이(focusX픽셀)에 있던 곳이 그 자리에 남습니다. GL 스레드에서 부릅니다. */
    fun zoomBy(factor: Float, focusX: Float) {
        val side = focusX / widthPixels - 0.5f
        val anchor = cameraX + side * viewWidth
        zoom = (zoom * factor).coerceIn(ZOOM_MIN, ZOOM_MAX)
        applyZoom()
        cameraX = anchor - side * viewWidth
    }

    /** 손가락을 dx픽셀 끈 만큼 카메라를 반대로 옮깁니다(오른쪽으로 끌면 왼쪽이 보임). GL 스레드에서 부릅니다. */
    fun panByPixels(dx: Float) {
        cameraX -= dx * viewWidth / widthPixels
    }

    /** 전장이 화면보다 좁으면 가운데에, 넓으면 전장 끝이 화면 밖으로 나가지 않게 카메라를 맞춥니다. */
    private fun clampCamera(fieldWidth: Float) {
        cameraX = if (fieldWidth <= viewWidth) fieldWidth / 2f else cameraX.coerceIn(viewWidth / 2f, fieldWidth - viewWidth / 2f)
    }

    /** 카메라 위치가 화면 가운데, 땅이 화면 아래에 오도록 바꿉니다. */
    private fun point(x: Float, y: Float) = center.apply {
        this.x = (x - cameraX) / (viewWidth / 2f)
        this.y = y / (viewHeight / 2f) - 1f
    }

    private fun size(width: Float, height: Float) = extent.apply {
        x = width / (viewWidth / 2f)
        y = height / (viewHeight / 2f)
    }

    private fun Renderer2D.box(centerX: Float, centerY: Float, width: Float, height: Float, color: Color) =
        drawRect(point(centerX, centerY), size(width, height), color)

    private fun Renderer2D.sprite(region: SpriteRegion, centerX: Float, centerY: Float, width: Float, height: Float, tint: Color, rotation: Float = 0f, flipX: Boolean = false) =
        drawSprite(region, point(centerX, centerY), size(width, height), tint, rotation, flipX)

    fun draw(renderer: Renderer2D, battle: Battle) {
        this.renderer = renderer
        time = battle.elapsed
        clampCamera(battle.fieldWidth)
        drawBackground(renderer, battle.setup.stage.zoneId)
        val shake = shoutProgress(battle)?.let { sin(it * 40f) * 5f * (1f - it) } ?: 0f
        drawAllyBase(renderer, battle.allyBase, shake, shouting = battle.shoutEffect > 0f)
        drawEnemyBase(renderer, battle.enemyBase, battle.fieldWidth)
        // 적을 먼저 그려 아군 도깨비가 앞에 보이게 합니다.
        for (fighter in battle.fighters) if (fighter.side == Side.ENEMY) drawFighter(renderer, fighter)
        for (fighter in battle.fighters) if (fighter.side == Side.ALLY) drawFighter(renderer, fighter)
        drawSparks(renderer, battle)
        drawShout(renderer, battle)
    }

    /**
     * 구역 배경 그림에 구역 색을 곱해 깝니다. 16:9 배경 한 장을 전장 0~1600에 깔고, 보이는 범위가 그보다 넓으면 좌우를 뒤집은 복사본을 이어 붙여 이음새 없이 채웁니다.
     * 화면이 더 높으면 그림 맨 윗줄을 위로 늘려 하늘을 채웁니다.
     */
    private fun drawBackground(renderer: Renderer2D, zoneId: Int) {
        val image = sprites.background(zoneId)
        val tint = BG_TINTS[(zoneId - 1).coerceIn(0, BG_TINTS.lastIndex)]
        val w = BattleConfig.WORLD_WIDTH
        val h = BattleConfig.WORLD_HEIGHT
        // i번째 장은 전장 x = i*w ~ (i+1)*w 를 덮습니다. 화면에 걸치는 장만 그립니다.
        val first = floor((cameraX - viewWidth / 2f) / w).toInt()
        val last = floor((cameraX + viewWidth / 2f) / w).toInt()
        val sky = if (viewHeight > h) image.crop(0f, 0f, 1f, 0.01f) else null
        for (i in first..last) {
            val x = HALF_W + i * w
            val flip = i % 2 != 0
            renderer.sprite(image, x, h / 2f, w, h, tint, flipX = flip)
            sky?.let { renderer.sprite(it, x, (h + viewHeight) / 2f, w, viewHeight - h + 1f, tint, flipX = flip) }
        }
    }

    /** 장승: 아군 기지. 앞면이 base.front에 오도록 왼쪽으로 세웁니다. */
    private fun drawAllyBase(renderer: Renderer2D, base: Base, shake: Float, shouting: Boolean) {
        val ground = BattleConfig.GROUND_Y
        val image = if (shouting) sprites.allyBaseShout else sprites.allyBase
        val width = ALLY_BASE_HEIGHT * image.widthPixels / image.heightPixels
        val x = base.front + BASE_OVERLAP - width / 2f + shake
        renderer.sprite(image, x, ground + ALLY_BASE_HEIGHT / 2f, width, ALLY_BASE_HEIGHT, hitTint(base.hitFlash))
        drawHpBar(renderer, x, ground + ALLY_BASE_HEIGHT + 24f, 150f, base.hp, base.maxHp)
    }

    /** 저승 문: 적 기지. 앞면이 base.front에 오도록 오른쪽으로 세웁니다. */
    private fun drawEnemyBase(renderer: Renderer2D, base: Base, fieldWidth: Float) {
        val ground = BattleConfig.GROUND_Y
        val image = sprites.enemyBase
        val width = ENEMY_BASE_HEIGHT * image.widthPixels / image.heightPixels
        // 앞면에 붙이되 전장 오른쪽 끝 밖으로 나가지 않게 합니다.
        val x = (base.front - BASE_OVERLAP + width / 2f).coerceAtMost(fieldWidth - 6f - width / 2f)
        renderer.sprite(image, x, ground + ENEMY_BASE_HEIGHT / 2f, width, ENEMY_BASE_HEIGHT, hitTint(base.hitFlash))
        drawHpBar(renderer, x, ground + ENEMY_BASE_HEIGHT + 24f, 150f, base.hp, base.maxHp)
    }

    private fun drawHpBar(renderer: Renderer2D, centerX: Float, centerY: Float, width: Float, hp: Int, maxHp: Int) {
        renderer.box(centerX, centerY, width + 6f, 18f, HP_BACK)
        val ratio = (hp.toFloat() / maxHp).coerceIn(0f, 1f)
        if (ratio > 0f) renderer.box(centerX - width / 2f + width * ratio / 2f, centerY, width * ratio, 12f, HP_FILL)
    }

    private class Pose(var dx: Float = 0f, var dy: Float = 0f, var rotation: Float = 0f)

    private val pose = Pose()

    /**
     * 넉백·쓰러짐 때 그림을 기울입니다. 회전은 화면 반시계 방향이 +이므로, 오른쪽을 보는 아군이 뒤로 젖히면 +입니다.
     * 넉백=뒤로 젖히며 살짝 뜸, 쓰러짐=뒤로 넘어가며 가라앉음. 다른 상태는 null입니다.
     */
    private fun pose(fighter: Fighter, height: Float): Pose? {
        val dir = fighter.side.direction
        val t = fighter.stateTime
        when (fighter.state) {
            FighterState.KNOCKBACK -> {
                pose.dx = 0f
                pose.rotation = 16f * dir
                pose.dy = height * 0.08f * (1f - (t / 0.4f).coerceAtMost(1f))
            }

            FighterState.DEAD -> {
                pose.dx = 0f
                pose.rotation = 70f * dir * (t / 0.35f).coerceAtMost(1f)
                pose.dy = -height * 0.15f * (t / Fighter.DEAD_SECONDS)
            }

            else -> return null
        }
        return pose
    }

    /**
     * 걷기·공격 프레임으로 그립니다. 그림의 앞발 끝(frontU)이 유닛 front에, 땅선(groundV)이 땅에 오게 놓고,
     * 걷기 1번의 몸 키(bodyHeight)가 진화 단계의 height가 되도록 크기를 맞춥니다.
     * 공격은 2~4번을 attackHitTime 동안, 5~8번을 나머지 시간 동안 보여 주어 5번에 들어가는 순간 맞습니다. 그 밖에는 1번(대기)입니다.
     */
    private fun drawFighter(renderer: Renderer2D, fighter: Fighter) {
        val spec = fighter.stats.look.motion
        val frames = sprites.motion(spec.id)
        val dir = fighter.side.direction
        val scale = fighter.stats.look.height / spec.bodyHeight
        val ground = BattleConfig.GROUND_Y - laneOffset(fighter)
        val alpha = fadeAlpha(fighter)
        // 떠다니는 장식은 걷기 프레임과 대기(공격 1번)에만 따로 있고, 그 밖의 공격 프레임에는 그림에 그대로 붙어 있습니다.
        var floating: SpriteRegion? = null
        val frame = when (fighter.state) {
            FighterState.WALK -> {
                val i = (fighter.walkTime / spec.walkSecondsPerFrame).toInt() % frames.walk.size
                floating = frames.floatWalk[i]
                frames.walk[i]
            }

            FighterState.ATTACK -> {
                val i = attackFrame(fighter.stateTime, fighter.stats.attackHitTime, fighter.stats.attackDuration)
                if (i == 0) floating = frames.floatIdle
                frames.attack[i]
            }

            else -> {
                floating = frames.floatIdle
                frames.attack[0]
            }
        }
        val pose = pose(fighter, fighter.stats.look.height)
        val width = spec.width * scale
        val height = spec.height * scale
        val centerX = fighter.front + dir * (spec.width / 2f - spec.frontU) * scale + (pose?.dx ?: 0f)
        val centerY = ground + (spec.groundV - spec.height / 2f) * scale + (pose?.dy ?: 0f)
        val bodyWidth = fighter.stats.look.height * 0.5f
        renderer.box(fighter.front - dir * bodyWidth * 0.6f, ground + 2f, bodyWidth, 8f, Color(0f, 0f, 0f, 0.25f * alpha))
        val fx = effects.hasEffects(fighter)
        if (fx) effects.drawBehind(fxDraw, fighter, ground, time, alpha)
        // 장식은 제자리에서 천천히 위아래로 둥실거립니다.
        val bob = sin(time * 2.2f + fighter.id) * fighter.stats.look.height * FLOAT_BOB
        floating?.takeIf { !frames.floatInFront }?.let { renderer.sprite(it, centerX, centerY + bob, width, height, tint(fighter, alpha), pose?.rotation ?: 0f, flipX = dir < 0) }
        renderer.sprite(frame, centerX, centerY, width, height, tint(fighter, alpha), pose?.rotation ?: 0f, flipX = dir < 0)
        floating?.takeIf { frames.floatInFront }?.let { renderer.sprite(it, centerX, centerY + bob, width, height, tint(fighter, alpha), pose?.rotation ?: 0f, flipX = dir < 0) }
        if (fx) effects.drawFront(fxDraw, fighter, ground, time, alpha)
        if (fighter.stats.boss && fighter.alive) drawHpBar(renderer, fighter.front - dir * bodyWidth * 0.6f, ground + fighter.stats.look.height + 26f, 120f, fighter.hp, fighter.stats.maxHp)
    }

    /** 공격 시작 후 [time]초에 보여 줄 프레임 번호(0부터). 준비 3장은 타격 전 시간을, 마무리 4장은 나머지 시간을 WINDUP·RECOVER 비율로 나눠 씁니다. */
    private fun attackFrame(time: Float, hitTime: Float, duration: Float): Int {
        if (time < hitTime) {
            var elapsed = 0f
            WINDUP.forEachIndexed { i, share -> elapsed += share * hitTime; if (time < elapsed) return 1 + i }
            return 3
        }
        val rest = (duration - hitTime).coerceAtLeast(0.01f)
        var elapsed = hitTime
        RECOVER.forEachIndexed { i, share -> elapsed += share * rest; if (time < elapsed) return 4 + i }
        return 0
    }

    /** 맞은 자리에서 커졌다가 사라지는 "퍽" 표시 */
    private fun drawSparks(renderer: Renderer2D, battle: Battle) {
        val image = sprites.hit
        for (spark in battle.sparks) {
            val p = spark.age / HitSpark.SECONDS
            val size = (if (spark.big) 110f else 70f) * (0.6f + 0.5f * p)
            val color = Color(1f, 1f, 1f, 1f - p * p)
            renderer.sprite(image, spark.x, spark.y, size, size, color, rotation = spark.x % 40f)
        }
    }

    /** 호통 연출 진행도(0→1). 연출 중이 아니면 null */
    private fun shoutProgress(battle: Battle): Float? =
        if (battle.shoutEffect <= 0f) null else 1f - battle.shoutEffect / BattleConfig.SHOUT_EFFECT_SECONDS

    /** 장승에서 호통 범위 끝까지 퍼지는 소리 물결과 화면 번쩍임 */
    private fun drawShout(renderer: Renderer2D, battle: Battle) {
        val p = shoutProgress(battle) ?: return
        val fade = 1f - p
        renderer.box(cameraX, viewHeight / 2f, viewWidth, viewHeight, Color(1f, 0.9f, 0.6f, 0.22f * fade * fade))
        val ground = BattleConfig.GROUND_Y
        val reach = battle.setup.shout.range
        val eased = 1f - (1f - p) * (1f - p)
        for (ring in 0 until 3) {
            val x = battle.allyBase.front + reach * (eased - ring * 0.12f)
            if (x < battle.allyBase.front) continue
            val height = 220f + ring * 50f
            renderer.box(x, ground + height / 2f, 16f - ring * 4f, height, Color(1f, 0.85f, 0.4f, 0.65f * fade))
        }
        renderer.box(battle.allyBase.front + reach * eased / 2f, ground + 4f, reach * eased, 8f, Color(1f, 0.85f, 0.4f, 0.4f * fade))
    }

    /** 같은 줄에 겹쳐 서도 구분되도록 유닛마다 몇 픽셀씩 아래로 내립니다. */
    private fun laneOffset(fighter: Fighter) = (fighter.id % 4) * 5f

    private fun fadeAlpha(fighter: Fighter) =
        if (fighter.state == FighterState.DEAD) (1f - fighter.stateTime / Fighter.DEAD_SECONDS).coerceIn(0f, 1f) else 1f

    /** 맞은 순간 붉은 기를 곱합니다. */
    private fun tint(fighter: Fighter, alpha: Float): Color {
        val fade = 1f - 0.5f * fighter.hitFlash
        return Color(1f, fade, fade, alpha)
    }

    /** 그림으로 그린 기지가 맞을 때 붉게 물들입니다. */
    private fun hitTint(amount: Float) = if (amount <= 0f) Color.WHITE else Color(1f, 1f - 0.45f * amount, 1f - 0.45f * amount)

    companion object {
        /** 떠다니는 장식이 위아래로 움직이는 폭(유닛 키에 대한 비율) */
        private const val FLOAT_BOB = 0.015f
        private val WINDUP = floatArrayOf(0.24f, 0.61f, 0.15f)
        private val RECOVER = floatArrayOf(0.33f, 0.2f, 0.21f, 0.26f)
        private const val HALF_W = BattleConfig.WORLD_WIDTH / 2f
        private const val ZOOM_MIN = 0.6f
        private const val ZOOM_MAX = 2f
        private const val ALLY_BASE_HEIGHT = 300f
        private const val ENEMY_BASE_HEIGHT = 310f
        /** 기지 그림 가장자리 여백만큼 앞면 쪽으로 살짝 겹쳐 놓습니다. */
        private const val BASE_OVERLAP = 12f

        /** 흑백 배경 그림에 곱하는 구역 색(1 연두, 2 연보라, 3 물빛, 4 푸른 회색, 5 붉은 기) */
        private val BG_TINTS = listOf(
            Color(1.00f, 0.97f, 0.86f),
            Color(0.92f, 0.89f, 0.99f),
            Color(0.86f, 0.94f, 1.00f),
            Color(0.88f, 0.91f, 0.98f),
            Color(1.00f, 0.86f, 0.83f),
        )
        private val HP_BACK = Color(0f, 0f, 0f, 0.7f)
        private val HP_FILL = Color(0.95f, 0.30f, 0.25f)
    }
}
