package io.legado.app.ui.main

import android.os.Bundle
import android.view.MenuItem
import androidx.fragment.app.Fragment
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.constant.EventBus
import io.legado.app.databinding.ActivityFragmentContainerBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.bottomBackground
import io.legado.app.lib.theme.primaryColor
import io.legado.app.ui.main.explore.ExploreFragment
import io.legado.app.ui.main.my.MyFragment
import io.legado.app.ui.main.rss.RssFragment
import io.legado.app.utils.ColorUtils
import io.legado.app.utils.applyNavigationBarPadding
import io.legado.app.utils.observeEvent
import io.legado.app.utils.setLightStatusBar
import io.legado.app.utils.setNavigationBarColorAuto
import io.legado.app.utils.viewbindingdelegate.viewBinding

/**
 * 独立承载「我的 / 发现 / 订阅」页面的容器 Activity
 */
class MainSubActivity : BaseActivity<ActivityFragmentContainerBinding>() {

    companion object {
        const val EXTRA_PAGE = "page"
        const val PAGE_MY = "my"
        const val PAGE_EXPLORE = "explore"
        const val PAGE_RSS = "rss"
    }

    override val binding by viewBinding(ActivityFragmentContainerBinding::inflate)

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        val page = intent.getStringExtra(EXTRA_PAGE) ?: PAGE_MY
        binding.fragmentContainer.applyNavigationBarPadding()
        if (!AppConfig.isEInkMode) {
            setLightStatusBar(ColorUtils.isColorLight(primaryColor))
            setNavigationBarColorAuto(bottomBackground)
        }
        if (savedInstanceState == null) {
            val fragment: Fragment = when (page) {
                PAGE_EXPLORE -> ExploreFragment()
                PAGE_RSS -> RssFragment()
                else -> MyFragment()
            }
            supportFragmentManager.beginTransaction()
                .replace(R.id.fragment_container, fragment, page)
                .commit()
        }
        binding.fragmentContainer.post {
            supportActionBar?.setDisplayHomeAsUpEnabled(true)
        }
    }

    override fun observeLiveBus() {
        super.observeLiveBus()
        observeEvent<String>(EventBus.RECREATE) {
            recreate()
        }
    }

    override fun onCompatOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            onBackPressedDispatcher.onBackPressed()
            return true
        }
        return super.onCompatOptionsItemSelected(item)
    }

}
