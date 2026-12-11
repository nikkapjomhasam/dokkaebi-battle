package kr.ac.lecture.mobilegame.game.battle.render

import kr.ac.lecture.mobilegame.game.battle.world.Fighter
import kr.ac.lecture.mobilegame.game.battle.world.FighterState
import kr.ac.lecture.mobilegame.foundation.graphics.Color
import kr.ac.lecture.mobilegame.foundation.graphics.sprite.SpriteRegion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** 월드 좌표(가운데 x·y, 폭·높이)로 그림 한 장을 그리는 함수. [BattlePainter]가 넘겨 줍니다. */
fun interface FxDraw {
    fun draw(region: SpriteRegion, x: Float, y: Float, width: Float, height: Float, color: Color, rotation: Float, additive: Boolean, flipX: Boolean)
}

/**
 * 울트라 슈퍼 레어 도깨비(왕·검·붓·초롱)에 붙는 움직이는 이펙트입니다. 그리기만 하고 규칙에는 영향이 없습니다.
 * 진화 단계(1~3)가 오를수록 이펙트가 많고 커집니다. 시간은 전투 경과 시간과 유닛 상태 시간으로만 계산해 따로 상태를 두지 않습니다.
 * [drawBehind]는 유닛 그림 뒤, [drawFront]는 앞에 그립니다.
 */
class UnitEffects(private val sprites: BattleSprites) {
    private enum class Kind { KING, SWORD, BRUSH, LANTERN }

    /** 한 유닛을 그릴 때 함께 쓰는 값. 매번 새로 만들지 않도록 하나를 고쳐 씁니다. */
    private class Ctx {
        lateinit var fighter: Fighter
        lateinit var kind: Kind
        var tier = 1
        var dir = 1
        var h = 100f
        var ground = 0f
        var bodyX = 0f
        var time = 0f
        var alpha = 1f
    }

    private val ctx = Ctx()

    fun hasEffects(fighter: Fighter) = kindOf(fighter) != null

    private fun kindOf(fighter: Fighter): Kind? = when (fighter.stats.id) {
        "king" -> Kind.KING
        "sword" -> Kind.SWORD
        "brush" -> Kind.BRUSH
        "lantern" -> Kind.LANTERN
        else -> null
    }

    private fun prepare(fighter: Fighter, ground: Float, time: Float, alpha: Float): Ctx? {
        val kind = kindOf(fighter) ?: return null
        return ctx.apply {
            this.fighter = fighter
            this.kind = kind
            tier = fighter.stats.look.motion.id.lastOrNull()?.digitToIntOrNull()?.coerceIn(1, 3) ?: 1
            dir = fighter.side.direction
            h = fighter.stats.look.height
            this.ground = ground
            bodyX = fighter.front - dir * h * 0.28f
            // 유닛마다 일렁임이 엇갈리게 시작 시각을 조금씩 다르게 둡니다.
            this.time = time + fighter.id * 0.37f
            this.alpha = alpha
        }
    }

    fun drawBehind(draw: FxDraw, fighter: Fighter, ground: Float, time: Float, alpha: Float) {
        val c = prepare(fighter, ground, time, alpha) ?: return
        when (c.kind) {
            Kind.KING -> {
                aura(draw, c, KING_BLUE, 0.20f + 0.08f * c.tier)
                if (c.tier >= 3) halo(draw, c)
                orbitWisps(draw, c)
            }

            Kind.SWORD -> {
                if (c.tier >= 2) aura(draw, c, SWORD_BLUE, 0.12f + 0.08f * c.tier)
                if (c.tier >= 2) afterimageGlow(draw, c)
                if (c.tier >= 3) backFlames(draw, c)
            }

            Kind.BRUSH -> {
                if (c.tier >= 2) aura(draw, c, INK_TEAL, 0.10f + 0.06f * c.tier)
                inkWisps(draw, c)
            }

            Kind.LANTERN -> lanternLight(draw, c)
        }
    }

    fun drawFront(draw: FxDraw, fighter: Fighter, ground: Float, time: Float, alpha: Float) {
        val c = prepare(fighter, ground, time, alpha) ?: return
        when (c.kind) {
            Kind.KING -> Unit

            Kind.SWORD -> Unit
            Kind.BRUSH -> Unit
            Kind.LANTERN -> embers(draw, c)
        }
        if (fighter.alive) hitEffect(draw, c)
    }

    // ── 몸 주위에 늘 보이는 것 ──

    /** 몸 뒤에서 숨 쉬듯 밝아졌다 어두워지는 빛 */
    private fun aura(draw: FxDraw, c: Ctx, color: Color, strength: Float) {
        val pulse = 0.75f + 0.25f * sin(c.time * 2.6f)
        val size = c.h * (1.5f + 0.1f * c.tier)
        draw.draw(sprites.fx("glow"), c.bodyX, c.ground + c.h * 0.5f, size, size * 1.1f, color.with(strength * pulse * c.alpha), 0f, true)
    }

    /** 천 년 도깨비 왕 머리 뒤 금빛 후광이 천천히 맥박칩니다. */
    private fun halo(draw: FxDraw, c: Ctx) {
        val pulse = 0.6f + 0.4f * sin(c.time * 1.8f)
        val size = c.h * 0.95f
        draw.draw(sprites.fx("glow"), c.bodyX - c.dir * c.h * 0.05f, c.ground + c.h * 0.92f, size, size, GOLD.with(0.45f * pulse * c.alpha), 0f, true)
        draw.draw(sprites.fx("spark"), c.bodyX - c.dir * c.h * 0.05f, c.ground + c.h * 0.92f, size * 0.9f, size * 0.9f, GOLD.with(0.35f * pulse * c.alpha), c.time * 12f, true)
    }

    /** 몸 뒤를 타원으로 천천히 도는 작은 도깨비불. 그림을 가리지 않도록 늘 몸 뒤에 그리고, 앞쪽을 지날 때는 흐려집니다. */
    private fun orbitWisps(draw: FxDraw, c: Ctx) {
        val count = c.tier
        val wisps = sprites.wisps
        for (i in 0 until count) {
            val angle = c.time * 1.3f + i * (2f * PI.toFloat() / count)
            val depth = sin(angle)
            val x = c.bodyX + cos(angle) * c.h * 0.58f
            val y = c.ground + c.h * (0.45f + 0.18f * depth) + sin(c.time * 3f + i) * c.h * 0.04f
            // 그림 4장이 서로 비슷해 크기도 조금씩 떨리게 해 일렁임을 살립니다.
            val size = c.h * 0.13f * (0.85f - 0.15f * depth) * (1f + 0.08f * sin(c.time * 17f + i * 2.1f))
            val frame = wisps[((c.time * 10f).toInt() + i) and 3]
            draw.draw(frame, x, y + size * 0.3f, size, size, Color.WHITE.with(c.alpha * (0.7f - 0.3f * depth)), 0f, false)
            draw.draw(sprites.fx("glow"), x, y, size * 1.8f, size * 1.8f, KING_BLUE.with(0.25f * c.alpha), 0f, true)
        }
    }

    /** 빠른 검 도깨비가 걸을 때 뒤로 남는 푸른 잔광 */
    private fun afterimageGlow(draw: FxDraw, c: Ctx) {
        if (c.fighter.state != FighterState.WALK) return
        for (i in 1..3) {
            val x = c.bodyX - c.dir * c.h * 0.18f * i
            val size = c.h * (1.0f - 0.12f * i)
            draw.draw(sprites.fx("glow"), x, c.ground + c.h * 0.5f, size * 0.7f, size, SWORD_BLUE.with(0.16f * c.alpha / i), 0f, true)
        }
    }

    /** 천 년 검귀 등에 꽂힌 검들 위로 일렁이는 푸른 불꽃 */
    private fun backFlames(draw: FxDraw, c: Ctx) {
        val wisps = sprites.wisps
        for (i in 0 until 3) {
            val x = c.bodyX - c.dir * c.h * (0.12f + 0.1f * i)
            val y = c.ground + c.h * (1.0f + 0.05f * sin(c.time * 4f + i)) - i * c.h * 0.04f
            val size = c.h * 0.2f * (1f + 0.1f * sin(c.time * 19f + i * 1.7f))
            draw.draw(wisps[((c.time * 11f).toInt() + i) and 3], x, y, size, size, Color.WHITE.with(0.85f * c.alpha), 0f, false)
        }
    }

    /** 붓 도깨비 둘레로 먹물 방울이 피어올라 흩어집니다. */
    private fun inkWisps(draw: FxDraw, c: Ctx) {
        val count = 2 + c.tier * 2
        val image = sprites.fx("ink_splash")
        for (i in 0 until count) {
            val p = fract(c.time / 2.2f + i / count.toFloat())
            val x = c.bodyX + c.h * (rand(c.fighter.id, i) - 0.5f) * 0.9f + sin(c.time * 1.5f + i) * c.h * 0.05f
            val y = c.ground + c.h * (0.15f + 1.0f * p)
            val size = c.h * (0.07f + 0.05f * rand(c.fighter.id, i + 7)) * (1f - 0.4f * p)
            draw.draw(image, x, y, size, size, Color.WHITE.with(0.8f * sin(p * PI.toFloat()) * c.alpha), i * 47f + c.time * 30f, false)
        }
    }

    /** 초롱 불빛: 초롱 둘레의 따뜻한 빛과 몸을 감싸는 은은한 빛. 천 년 등불은 둘레의 작은 초롱들도 빛납니다. */
    private fun lanternLight(draw: FxDraw, c: Ctx) {
        val flicker = 0.8f + 0.12f * sin(c.time * 7f) + 0.08f * sin(c.time * 13f)
        val big = c.h * (1.6f + 0.2f * c.tier)
        draw.draw(sprites.fx("glow"), c.bodyX, c.ground + c.h * 0.55f, big, big, WARM.with((0.16f + 0.06f * c.tier) * flicker * c.alpha), 0f, true)
        val lx = c.fighter.front + c.dir * c.h * 0.05f
        val ly = c.ground + c.h * 0.8f
        val small = c.h * (0.55f + 0.1f * c.tier)
        draw.draw(sprites.fx("glow"), lx, ly, small, small, WARM.with(0.55f * flicker * c.alpha), 0f, true)
        if (c.tier >= 3) {
            for (i in 0 until 4) {
                val angle = i * 1.7f + 0.6f
                val x = c.bodyX + cos(angle) * c.h * 0.42f
                val y = c.ground + c.h * (0.55f + 0.32f * sin(angle)) + sin(c.time * 2.4f + i) * c.h * 0.03f
                draw.draw(sprites.fx("glow"), x, y, c.h * 0.3f, c.h * 0.3f, WARM.with(0.5f * flicker * c.alpha), 0f, true)
            }
        }
    }

    /** 초롱에서 떠오르는 불티 */
    private fun embers(draw: FxDraw, c: Ctx) {
        val count = 3 + c.tier * 2
        for (i in 0 until count) {
            val p = fract(c.time / 1.9f + i / count.toFloat())
            val x = c.fighter.front + c.dir * c.h * 0.05f + c.h * (rand(c.fighter.id, i) - 0.5f) * 0.5f + sin(c.time * 3f + i * 1.3f) * c.h * 0.06f
            val y = c.ground + c.h * (0.7f + 0.7f * p)
            val size = c.h * (0.07f + 0.04f * rand(c.fighter.id, i + 3))
            draw.draw(sprites.fx("spark"), x, y, size, size, WARM.with((1f - p) * c.alpha), c.time * 90f + i * 30f, true)
        }
    }

    // ── 타격 순간 ──

    /** 공격 5번 프레임(타격) 이후 잠깐 보이는 이펙트. 진행도 q는 0→1입니다. */
    private fun hitEffect(draw: FxDraw, c: Ctx) {
        val f = c.fighter
        if (f.state != FighterState.ATTACK || f.stateTime < f.stats.attackHitTime) return
        val since = f.stateTime - f.stats.attackHitTime
        val reach = f.stats.hitReach
        val grow = 0.8f + 0.2f * c.tier
        when (c.kind) {
            Kind.KING -> {
                val q = since / 0.5f
                if (q >= 1f) return
                val x = f.front + c.dir * reach * 0.6f
                val y = c.ground + c.h * 0.22f
                val size = c.h * (0.45f + 0.45f * easeOut(q)) * (0.85f + 0.1f * c.tier)
                draw.draw(sprites.fx("fireburst"), x, y, size, size, Color.WHITE.with(0.85f * (1f - q) * c.alpha), q * 20f * c.dir, true)
                draw.draw(sprites.fx("glow"), x, y, size * 1.2f, size, KING_BLUE.with(0.35f * (1f - q) * c.alpha), 0f, true)
            }

            Kind.SWORD -> {
                val q = since / 0.24f
                if (q >= 1f) return
                val x = f.front + c.dir * c.h * 0.3f
                val y = c.ground + c.h * 0.55f
                val w = c.h * (1.4f + 0.3f * easeOut(q)) * grow
                val slash = sprites.fx("slash")
                draw.draw(slash, x, y, w, w * slash.heightPixels / slash.widthPixels, Color.WHITE.with((1f - q * q) * c.alpha), -c.dir * 8f * q, true, c.dir < 0)
                sparks(draw, c, f.front + c.dir * reach * 0.7f, y - c.h * 0.05f, since, count = 3 + c.tier, color = SWORD_BLUE)
            }

            Kind.BRUSH -> {
                val q = since / 0.55f
                if (q >= 1f) return
                val reveal = easeOut((since / 0.12f).coerceAtMost(1f))
                val fade = 1f - ((q - 0.5f) / 0.5f).coerceIn(0f, 1f)
                val w = c.h * 1.9f * grow
                val sx = f.front + c.dir * (reach * 0.45f - w * (1f - reveal) * 0.5f)
                val stroke = sprites.fx("ink_stroke")
                draw.draw(stroke, sx, c.ground + c.h * 0.5f, w * reveal, w * stroke.heightPixels / stroke.widthPixels, Color.WHITE.with(0.9f * fade * c.alpha), 0f, false, c.dir < 0)
                val tx = f.front + c.dir * reach
                val splash = c.h * (0.4f + 0.5f * easeOut(q)) * grow
                draw.draw(sprites.fx("ink_splash"), tx, c.ground + c.h * 0.35f, splash, splash, Color.WHITE.with(fade * c.alpha), f.id * 37f, false)
                if (c.tier >= 3) {
                    val stamp = (since / 0.1f).coerceAtMost(1f)
                    val size = c.h * 0.45f * (1.6f - 0.6f * stamp)
                    draw.draw(sprites.fx("seal"), tx, c.ground + c.h * 0.75f, size, size, Color.WHITE.with(stamp * fade * c.alpha), -8f * c.dir, false)
                }
            }

            Kind.LANTERN -> {
                val q = since / 0.45f
                if (q >= 1f) return
                val x = f.front + c.dir * reach * 0.75f
                val y = c.ground + c.h * 0.3f
                val size = c.h * (0.7f + 1.0f * easeOut(q)) * grow
                draw.draw(sprites.fx("lightburst"), x, y, size, size, Color.WHITE.with((1f - q) * c.alpha), q * 30f, true)
                sparks(draw, c, x, y, since, count = 4 + c.tier, color = WARM)
            }
        }
    }

    /** 맞은 자리에서 사방으로 튀는 빛 불티 */
    private fun sparks(draw: FxDraw, c: Ctx, x: Float, y: Float, t: Float, count: Int, color: Color) {
        if (t > 0.35f) return
        val fade = 1f - t / 0.35f
        for (i in 0 until count) {
            val angle = rand(c.fighter.id, i + 20) * 2f * PI.toFloat()
            val dist = c.h * (0.3f + 0.5f * rand(c.fighter.id, i + 40)) * easeOut(t / 0.35f)
            val size = c.h * 0.12f * fade
            draw.draw(sprites.fx("spark"), x + cos(angle) * dist, y + sin(angle) * dist, size, size, color.with(fade * c.alpha), angle * 57f, true)
        }
    }

    private fun FxDraw.draw(region: SpriteRegion, x: Float, y: Float, width: Float, height: Float, color: Color, rotation: Float, additive: Boolean) =
        draw(region, x, y, width, height, color, rotation, additive, false)

    companion object {
        /** 이펙트가 붙는 유닛 id(울트라 슈퍼 레어) */
        val UNIT_IDS = setOf("king", "sword", "brush", "lantern")

        /** 이펙트에 쓰는 fx_ 그림 이름(도깨비불 4장 제외) */
        val FX_NAMES = listOf("glow", "spark", "fireburst", "slash", "ink_stroke", "ink_splash", "seal", "lightburst")

        private val KING_BLUE = Color(0.35f, 0.65f, 1f)
        private val SWORD_BLUE = Color(0.45f, 0.8f, 1f)
        private val INK_TEAL = Color(0.25f, 0.75f, 0.7f)
        private val WARM = Color(1f, 0.7f, 0.3f)
        private val GOLD = Color(1f, 0.82f, 0.35f)

        private fun Color.with(alpha: Float) = Color(red, green, blue, alpha.coerceIn(0f, 1f))
        private fun fract(v: Float) = v - kotlin.math.floor(v)
        private fun easeOut(t: Float) = 1f - (1f - t) * (1f - t)

        /** 유닛 번호와 순번으로 늘 같은 0~1 값을 냅니다(매 프레임 같은 자리에 그리도록). */
        private fun rand(a: Int, b: Int): Float {
            var x = a * 374761393 + b * 668265263
            x = (x xor (x ushr 13)) * 1274126177
            return ((x xor (x ushr 16)) and 0xFFFF) / 65535f
        }
    }
}
