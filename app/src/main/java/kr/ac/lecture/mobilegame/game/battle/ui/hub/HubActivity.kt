package kr.ac.lecture.mobilegame.game.battle.ui.hub

import kr.ac.lecture.mobilegame.ScreenSetup
import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.window.OnBackInvokedDispatcher
import kr.ac.lecture.mobilegame.BuildConfig
import kr.ac.lecture.mobilegame.dp
import kr.ac.lecture.mobilegame.game.battle.audio.GameAudio
import kr.ac.lecture.mobilegame.game.battle.audio.Music
import kr.ac.lecture.mobilegame.game.battle.data.BattleData
import kr.ac.lecture.mobilegame.game.battle.data.BattleRepository
import kr.ac.lecture.mobilegame.game.battle.net.ServerClock
import kr.ac.lecture.mobilegame.game.battle.rules.PlayerProgress
import kr.ac.lecture.mobilegame.game.battle.rules.ProgressRules
import kr.ac.lecture.mobilegame.game.battle.rules.ProgressStore
import kr.ac.lecture.mobilegame.game.battle.ui.BattleActivity
import kr.ac.lecture.mobilegame.game.battle.ui.BattleBackdrop
import kr.ac.lecture.mobilegame.game.battle.ui.BattleUi

/** 화면이 진행 상황을 읽고 바꿀 때 쓰는 창구입니다. */
interface HubHost {
    val activity: Activity
    val data: BattleData
    val rules: ProgressRules
    val progress: PlayerProgress

    /** 바뀐 진행 상황을 저장하고 화면을 다시 그립니다. */
    fun commit(next: PlayerProgress)
    fun startStage(stageId: String)
    /** 출격 화면에서 편성을 바꾸러 갈 때 씁니다. 편성 화면에서 뒤로 가면 출격 화면으로 돌아옵니다. */
    fun openLineup()
    /** 화면 전체를 흐리게 덮고 가운데에 창을 띄웁니다. 창 밖을 누르거나 뒤로 가면 닫힙니다. build가 받는 함수를 부르면 닫힙니다. */
    fun openPopup(build: (close: () -> Unit) -> View)
}

/** 홈에서 들어가는 화면 하나. 진행 상황이 바뀔 때마다 [build]로 내용을 새로 만듭니다. */
interface HubTab {
    val title: Int
    /** 홈 버튼에 붙는 아이콘 그림 이름(res/drawable-nodpi) */
    val icon: String
    /** true면 화면 전체를 세로로 스크롤합니다. 스스로 목록을 나눠 스크롤하는 화면은 false입니다. */
    val scrolls: Boolean get() = true
    /** 받을 보상이 있으면 true. 홈 버튼에 빨간 점을 붙입니다. */
    fun hasNews(host: HubHost): Boolean = false
    /** 다른 화면에 있다가 이 화면으로 들어올 때 불립니다. */
    fun onOpen() = Unit
    fun build(host: HubHost): View
}

/**
 * 홈과 그 아래 화면들 사이의 이동, 진행 상황 읽기·저장을 맡습니다.
 * 홈 화면 모양은 [HomeScreen], 위 막대는 [HubTopBar], 각 하위 화면은 [HubTab] 구현이 그립니다.
 * 출격 → 구역·스테이지 고르기 → 편성 확인 후 출격, 이 순서로 전투에 들어갑니다.
 */
class HubActivity : Activity(), HubHost {
    override val activity get() = this
    override lateinit var data: BattleData
    override lateinit var rules: ProgressRules
    override lateinit var progress: PlayerProgress
    private lateinit var store: ProgressStore

    private val stageTab = StageTab()
    private val lineupTab = LineupTab()
    private val tabs = listOf(stageTab, lineupTab, UpgradeTab(), GachaTab(), MissionTab(), ExpeditionTab())
    private val home = HomeScreen(this)
    /** 열려 있는 화면. null이면 홈입니다. */
    private var current: HubTab? = null
    /** 편성 화면에서 뒤로 가면 돌아갈 화면(출격 화면에서 왔을 때) */
    private var returnTo: HubTab? = null
    private lateinit var root: FrameLayout
    /**
     * 지금 보이는 하위 화면과 그 안에서 바뀌는 부분(위 막대·내용)을 담는 칸.
     * 같은 화면을 다시 그릴 때(강화·편성 변경 등)는 화면 틀·배경·스크롤은 그대로 두고 이 두 칸만 바꿔 깜빡임과 스크롤 튐을 막습니다.
     */
    private var shownTab: HubTab? = null
    private var topSlot: FrameLayout? = null
    private var bodySlot: FrameLayout? = null
    private var popup: View? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        data = BattleRepository.data(this)
        rules = ProgressRules(data)
        store = ProgressStore(this, rules)
        progress = store.load()
        GameAudio.init(this)
        current = savedInstanceState?.getInt(KEY_SCREEN, -1)?.let { tabs.getOrNull(it) }
        root = FrameLayout(this).apply { setBackgroundColor(BattleUi.PAPER_DARK) }
        setContentView(root)
        ScreenSetup.hideSystemBars(this)
        if (Build.VERSION.SDK_INT >= 33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT) { onBack() }
        }
    }

    override fun onResume() {
        super.onResume()
        // 전투에서 돌아오면 보상이 저장돼 있으므로 다시 읽습니다.
        progress = store.load()
        refresh()
        GameAudio.music(Music.HOME)
        // 서버에 적힌 토벌은 서버 시간을 받아야 끝났는지 정확히 알 수 있으므로, 받으면 홈의 빨간 점을 다시 그립니다.
        if (ServerClock.now() == null) ServerClock.sync { ok -> if (ok && !isDestroyed) refresh() }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_SCREEN, tabs.indexOf(current))
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) ScreenSetup.hideSystemBars(this)
    }

    override fun commit(next: PlayerProgress) {
        progress = next
        store.save(next)
        refresh()
    }

    override fun startStage(stageId: String) = startActivity(BattleActivity.intent(this, stageId))

    override fun openLineup() {
        returnTo = current
        show(lineupTab)
    }

    override fun openPopup(build: (close: () -> Unit) -> View) {
        // 방금 다시 그린 화면은 자리 잡기가 끝난 뒤에 복사해야 흐린 배경에 제대로 담깁니다.
        if (root.isLayoutRequested) {
            root.post { openPopup(build) }
            return
        }
        closePopup()
        val content = findViewById<FrameLayout>(android.R.id.content)
        val cover = FrameLayout(this).apply {
            isClickable = true
            setOnClickListener { closePopup() }
        }
        BattleBackdrop.blurred(root)?.let {
            cover.addView(ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_XY; setImageBitmap(it) }, FrameLayout.LayoutParams(-1, -1))
        }
        cover.addView(View(this).apply { setBackgroundColor(Color.argb(110, 0, 0, 0)) }, FrameLayout.LayoutParams(-1, -1))
        cover.addView(build(::closePopup).apply { isClickable = true }, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        popup = cover
        content.addView(cover, FrameLayout.LayoutParams(-1, -1))
    }

    private fun closePopup() {
        popup?.let { findViewById<FrameLayout>(android.R.id.content).removeView(it) }
        popup = null
    }

    private fun show(tab: HubTab?) {
        if (tab !== current) tab?.onOpen()
        current = tab
        refresh()
    }

    private fun onBack() {
        when {
            popup != null -> closePopup()
            current == null -> finish()
            current === lineupTab && returnTo != null -> show(returnTo).also { returnTo = null }
            else -> show(null)
        }
    }

    // API 33 이상은 onCreate에서 등록한 OnBackInvokedCallback이 받고, 이 함수는 그보다 낮은 기기에서만 불립니다.
    @Deprecated("API 33 미만에서만 불립니다.")
    @SuppressLint("GestureBackNavigation")
    override fun onBackPressed() = onBack()

    private fun refresh() {
        // 홈을 떠나거나 다시 그리면 반복 연출(출격 버튼 맥박)을 멈춥니다. 홈이면 새로 시작합니다.
        home.stopAnimations()
        val tab = current
        val top = topSlot
        val body = bodySlot
        if (tab != null && tab === shownTab && top != null && body != null) {
            top.removeAllViews()
            top.addView(topBar(tab))
            body.removeAllViews()
            body.addView(tab.build(this))
            return
        }
        shownTab = null
        topSlot = null
        bodySlot = null
        root.removeAllViews()
        val screen = tab?.let(::screenView) ?: homeView()
        ScreenSetup.applyInsets(screen)
        root.addView(screen, FrameLayout.LayoutParams(-1, -1))
    }

    private fun homeView(): View = home.build(
        topBar = topBar(null),
        stageTab = stageTab,
        menuTabs = tabs.drop(1),
        hasNews = { it.hasNews(this) },
        debugTools = if (BuildConfig.DEBUG_BLOCK) HubDebugTools.build(this, store::reset) else null,
        open = ::show,
    )

    override fun onPause() {
        home.pauseAnimations()
        GameAudio.pauseMusic()
        super.onPause()
    }

    override fun onDestroy() {
        home.stopAnimations()
        super.onDestroy()
    }

    private fun screenView(tab: HubTab): View {
        val screen = FrameLayout(this)
        screen.addView(image("hub_bg").apply { scaleType = ImageView.ScaleType.CENTER_CROP }, FrameLayout.LayoutParams(-1, -1))
        val column = BattleUi.column(this)
        val top = FrameLayout(this).apply { addView(topBar(tab)) }
        column.addView(top, BattleUi.fillWidth())
        val body = FrameLayout(this).apply { addView(tab.build(this@HubActivity)) }
        if (tab.scrolls) {
            body.setPadding(dp(16), dp(10), dp(16), dp(16))
            column.addView(ScrollView(this).apply { addView(body) }, LinearLayout.LayoutParams(-1, 0, 1f))
        } else {
            column.addView(body, LinearLayout.LayoutParams(-1, 0, 1f))
        }
        screen.addView(column, FrameLayout.LayoutParams(-1, -1))
        shownTab = tab
        topSlot = top
        bodySlot = body
        return screen
    }

    private fun topBar(tab: HubTab?): View = HubTopBar.build(this, tab, progress, ::onBack)

    private fun image(name: String) = BattleUi.namedImage(this, name)

    companion object {
        private const val KEY_SCREEN = "screen"
    }
}
