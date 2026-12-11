package kr.ac.lecture.mobilegame.game.battle.render

import kr.ac.lecture.mobilegame.foundation.graphics.ResourceManager
import kr.ac.lecture.mobilegame.foundation.graphics.sprite.SpriteRegion

/**
 * 전투에 쓰는 그림을 GPU에 올려 둡니다. GL 스레드에서 만들고 씁니다.
 * 그림은 res/drawable-nodpi 의 파일 이름으로 찾으며, [drawableId]가 이름을 리소스 번호로 바꿉니다.
 */
class BattleSprites(private val resources: ResourceManager, private val drawableId: (String) -> Int) {
    private val cache = HashMap<String, SpriteRegion>()

    /** 한 번 올린 그림은 기억해 둡니다. */
    private fun named(name: String): SpriteRegion = cache.getOrPut(name) { SpriteRegion(resources.texture(drawableId(name)), 0f, 0f, 1f, 1f) }

    /** 구역 배경 bg_zone<번호> 그림 (16:9, 아래 30%가 땅) */
    fun background(zoneId: Int) = named("bg_zone$zoneId")

    val allyBase get() = named("base_jangseung")
    /** 장승 호통 중에 보여 줄 입 벌린 장승 */
    val allyBaseShout get() = named("base_jangseung_shout")
    val enemyBase get() = named("base_gate")
    val hit get() = named("fx_hit")

    /** 전투 중 처음 나올 때 멈칫하지 않도록 미리 올립니다. */
    fun preload(zoneId: Int, motionIds: Iterable<String>) {
        background(zoneId)
        allyBase
        allyBaseShout
        enemyBase
        hit
        motionIds.forEach { motion(it) }
    }

    /** 울트라 슈퍼 레어 이펙트 그림(res/drawable-nodpi/fx_<이름>) */
    fun fx(name: String) = named("fx_$name")

    /** 푸른 도깨비불이 일렁이는 4장 */
    val wisps by lazy { (1..4).map { fx("wisp_$it") } }

    /** 이펙트를 쓰는 유닛이 편성에 있으면 전투 시작 전에 올려 둡니다. */
    fun preloadEffects() {
        wisps
        UnitEffects.FX_NAMES.forEach { fx(it) }
    }

    /**
     * 걷기·공격 프레임 8장씩. 그림에서 떼어 낸 떠다니는 장식(부적·후광)이 있으면 걷기 8장과 대기(공격 1번)에 따로 붙습니다.
     * 장식은 anim_<id>_float_*(몸 뒤) 또는 anim_<id>_floatfront_*(몸 앞) 그림이고, 없는 유닛은 null입니다.
     */
    class Motion(
        val walk: List<SpriteRegion>,
        val attack: List<SpriteRegion>,
        val floatWalk: List<SpriteRegion?>,
        val floatIdle: SpriteRegion?,
        val floatInFront: Boolean,
    )

    private val motions = HashMap<String, Motion>()

    fun motion(id: String): Motion = motions.getOrPut(id) {
        val front = optional("anim_${id}_floatfront_walk_1") != null
        val prefix = if (front) "anim_${id}_floatfront" else "anim_${id}_float"
        Motion(
            (1..FRAMES).map { named("anim_${id}_walk_$it") },
            (1..FRAMES).map { named("anim_${id}_attack_$it") },
            (1..FRAMES).map { optional("${prefix}_walk_$it") },
            optional("${prefix}_attack_1"),
            front,
        )
    }

    /** 있으면 올리고 없으면 null(떠다니는 장식처럼 일부 유닛에만 있는 그림) */
    private fun optional(name: String): SpriteRegion? = runCatching { named(name) }.getOrNull()

    companion object {
        const val FRAMES = 8
    }
}
