package kr.ac.lecture.mobilegame.game.battle.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.SystemClock
import android.util.Log
import kr.ac.lecture.mobilegame.R

/** 짧은 효과음. minGapMs 안에 다시 울리면 무시해 한꺼번에 많이 맞아도 소리가 뭉개지지 않게 합니다. */
enum class Sfx(val res: Int, val volume: Float = 1f, val minGapMs: Long = 0) {
    TAP(R.raw.sfx_tap, 0.6f, 40),
    SUMMON(R.raw.sfx_summon, 0.7f, 60),
    HIT(R.raw.sfx_hit, 0.45f, 70),
    HIT_BIG(R.raw.sfx_hit_big, 0.7f, 110),
    ENEMY_DOWN(R.raw.sfx_enemy_down, 0.55f, 120),
    BOSS(R.raw.sfx_boss, 0.9f),
    SHOUT(R.raw.sfx_shout, 1f),
    POT(R.raw.sfx_pot, 0.8f),
    GACHA_SHAKE(R.raw.sfx_gacha_shake, 0.8f, 150),
    GACHA_FLASH(R.raw.sfx_gacha_flash, 0.8f),
    GACHA_REVEAL(R.raw.sfx_gacha_reveal, 0.8f),
    GACHA_RARE(R.raw.sfx_gacha_rare, 0.9f),
}

/** 반복해서 까는 배경음과 한 번만 나오는 짧은 곡(승리·패배). */
enum class Music(val res: Int, val loop: Boolean, val volume: Float) {
    HOME(R.raw.bgm_home, true, 0.55f),
    BATTLE(R.raw.bgm_battle, true, 0.5f),
    VICTORY(R.raw.jingle_victory, false, 0.8f),
    DEFEAT(R.raw.jingle_defeat, false, 0.8f),
}

/**
 * 앱 전체에서 하나만 쓰는 소리 담당입니다.
 * 효과음은 SoundPool(짧은 소리 여러 개 동시 재생), 음악은 MediaPlayer(긴 파일 스트리밍)로 냅니다.
 * 같은 배경음을 다시 요청하면 이어서 틀기 때문에 메인 화면 → 홈으로 넘어가도 음악이 끊기지 않습니다.
 */
// 화면(Activity)이 아니라 앱 전체 Context만 담으므로 화면이 닫혀도 새지 않습니다.
@SuppressLint("StaticFieldLeak")
object GameAudio {
    private const val TAG = "GameAudio"
    private var app: Context? = null
    private var pool: SoundPool? = null
    private val samples = IntArray(Sfx.entries.size)
    private val ready = BooleanArray(Sfx.entries.size)
    private val lastPlayed = LongArray(Sfx.entries.size)
    private var player: MediaPlayer? = null
    private var playing: Music? = null

    @Synchronized
    fun init(context: Context) {
        if (pool != null) return
        app = context.applicationContext
        val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        pool = SoundPool.Builder().setMaxStreams(8).setAudioAttributes(attributes).build().apply {
            setOnLoadCompleteListener { _, sample, status ->
                if (status == 0) synchronized(this@GameAudio) { samples.indexOf(sample).takeIf { it >= 0 }?.let { ready[it] = true } }
            }
            Sfx.entries.forEach { samples[it.ordinal] = load(app, it.res, 1) }
        }
    }

    /** 어느 스레드에서 불러도 됩니다(전투 계산을 하는 GL 스레드 포함). */
    @Synchronized
    fun play(sfx: Sfx) {
        val pool = pool ?: return
        if (!ready[sfx.ordinal]) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastPlayed[sfx.ordinal] < sfx.minGapMs) return
        lastPlayed[sfx.ordinal] = now
        pool.play(samples[sfx.ordinal], sfx.volume, sfx.volume, 1, 0, 1f)
    }

    /** 음악을 틉니다. 같은 곡이 이미 걸려 있으면 멈춘 자리에서 이어 갑니다. */
    @Synchronized
    fun music(music: Music) {
        val context = app ?: return
        val current = player
        if (playing == music && current != null) {
            if (!current.isPlaying && music.loop) current.start()
            return
        }
        stopMusic()
        val next = MediaPlayer.create(context, music.res) ?: run { Log.w(TAG, "음악을 열 수 없음: $music"); return }
        next.isLooping = music.loop
        next.setVolume(music.volume, music.volume)
        next.start()
        player = next
        playing = music
    }

    /** 화면을 벗어날 때 부릅니다. 돌아와서 같은 곡을 요청하면 이어서 나옵니다. */
    @Synchronized
    fun pauseMusic() {
        player?.takeIf { it.isPlaying }?.pause()
    }

    @Synchronized
    fun stopMusic() {
        player?.release()
        player = null
        playing = null
    }
}
