@file:Suppress("DEPRECATION")

package io.legado.app.ui.book.toc

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import android.widget.EditText
import android.widget.ImageView
import androidx.activity.viewModels
import androidx.appcompat.widget.ActionMenuView
import androidx.appcompat.widget.SearchView
import androidx.appcompat.widget.Toolbar
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.allViews
import androidx.core.view.children
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentPagerAdapter
import androidx.viewpager.widget.ViewPager
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.constant.Theme
import io.legado.app.data.entities.Book
import io.legado.app.databinding.ActivityChapterListBinding
import io.legado.app.help.book.isLocalTxt
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.PaperTheme
import io.legado.app.lib.theme.getPrimaryTextColor
import io.legado.app.lib.theme.getSecondaryTextColor
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.model.ReadBook
import io.legado.app.ui.about.AppLogDialog
import io.legado.app.ui.book.searchContent.SearchContentFragment
import io.legado.app.ui.book.searchContent.SearchContentViewModel
import io.legado.app.ui.book.toc.rule.TxtTocRuleDialog
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.widget.dialog.WaitDialog
import io.legado.app.ui.widget.number.NumberPickerDialog
import io.legado.app.utils.ColorUtils
import io.legado.app.utils.applyTint
import io.legado.app.utils.getCompatDrawable
import io.legado.app.utils.hideSoftInput
import io.legado.app.utils.setOnApplyWindowInsetsListenerCompat
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.showSoftInput
import io.legado.app.utils.viewbindingdelegate.viewBinding

/**
 * 目录 / 搜索 / 书签 三页统一悬浮弹窗
 */
class TocActivity : VMBaseActivity<ActivityChapterListBinding, TocViewModel>(
    theme = Theme.Transparent,
    imageBg = false
), TxtTocRuleDialog.CallBack {

    companion object {
        const val TAB_TOC = 0
        const val TAB_SEARCH = 1
        const val TAB_BOOKMARK = 2
    }

    override val binding by viewBinding(ActivityChapterListBinding::inflate)
    override val viewModel by viewModels<TocViewModel>()

    private var menu: Menu? = null
    private var tocSearchView: SearchView? = null
    private var contentSearchView: SearchView? = null
    private var searchFragment: SearchContentFragment? = null
    private var sheetSurface: Int = 0
    private var sheetLight: Boolean = true
    private var pendingSearchWord: String? = null
    private val waitDialog by lazy { WaitDialog(this) }
    private val exportDir = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            when (it.requestCode) {
                1 -> viewModel.saveBookmark(uri)
                2 -> viewModel.saveBookmarkMd(uri)
            }
        }
    }

    override fun initTheme() {
        super.initTheme()
        setTheme(R.style.AppTheme_Transparent)
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    }

    override fun finish() {
        super.finish()
        overridePendingTransition(R.anim.anim_none, R.anim.sheet_out_right)
    }

    override fun setupSystemBar() {
        super.setupSystemBar()
        window.statusBarColor = Color.TRANSPARENT
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        val noEnterAnim = intent.getBooleanExtra("noEnterAnim", false)
        if (noEnterAnim) {
            overridePendingTransition(R.anim.anim_none, R.anim.anim_none)
        } else {
            overridePendingTransition(R.anim.sheet_in_right, R.anim.anim_none)
            binding.sheetScrim.alpha = 0f
            binding.sheetScrim.animate()
                .alpha(1f)
                .setDuration(240L)
                .setInterpolator(AnimationUtils.loadInterpolator(this, R.interpolator.apple_ease_out))
                .start()
        }
        binding.sheetScrim.setOnClickListener { finish() }
        val initialTopMargin = (binding.sheet.layoutParams as? ViewGroup.MarginLayoutParams)?.topMargin ?: 0
        val initialBottomMargin = (binding.sheet.layoutParams as? ViewGroup.MarginLayoutParams)?.bottomMargin ?: 0
        binding.sheet.setOnApplyWindowInsetsListenerCompat { v, insets ->
            val statusBarTop = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            val bottomInset = insets.getInsets(
                WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.ime()
            ).bottom
            (v.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
                val targetTop = statusBarTop + initialTopMargin
                val targetBottom = bottomInset + initialBottomMargin
                if (lp.topMargin != targetTop || lp.bottomMargin != targetBottom) {
                    lp.topMargin = targetTop
                    lp.bottomMargin = targetBottom
                    v.layoutParams = lp
                }
            }
            insets
        }
        applySheetTheme()
        initEmbeddedSearchView()
        val initialTab = intent.getIntExtra("initialTab", TAB_TOC).coerceIn(TAB_TOC, TAB_BOOKMARK)
        pendingSearchWord = intent.getStringExtra("searchWord")?.takeIf { it.isNotBlank() }
        binding.viewPager.offscreenPageLimit = 2
        binding.viewPager.adapter = TabFragmentPageAdapter()
        binding.viewPager.addOnPageChangeListener(object : ViewPager.SimpleOnPageChangeListener() {
            override fun onPageSelected(position: Int) {
                binding.segmentBar.select(position)
                if (position != TAB_SEARCH) {
                    contentSearchView?.clearFocus()
                    binding.sheet.hideSoftInput()
                }
                upHeader(position)
                updateMenuVisibility(position)
            }
        })
        if (initialTab != TAB_TOC) {
            binding.viewPager.setCurrentItem(initialTab, false)
            binding.segmentBar.select(initialTab)
        }
        binding.segmentBar.onSegmentClick = { index ->
            binding.viewPager.setCurrentItem(index, true)
        }
        upHeader(initialTab)
        viewModel.bookData.observe(this) {
            updateMenuVisibility(binding.viewPager.currentItem)
        }
        intent.getStringExtra("bookUrl")?.let {
            viewModel.initBook(it)
        }
    }

    private fun applySheetTheme() {
        sheetSurface = PaperTheme.sheetSurfaceColor(this)
        sheetLight = ColorUtils.isColorLight(sheetSurface)
        val headerInk = getSecondaryTextColor(sheetLight)
        val primaryInk = getPrimaryTextColor(sheetLight)
        val dividerColor = ColorUtils.adjustAlpha(headerInk, 0.25f)
        (binding.sheet.background?.mutate() as? GradientDrawable)?.setColor(sheetSurface)
        binding.titleDivider.setBackgroundColor(dividerColor)
        binding.segmentBar.applySurface(sheetSurface)
        binding.titleBar.apply {
            setBackgroundColor(Color.TRANSPARENT)
            elevation = 0f
            titleStartAligned = true
            showBottomDivider = false
            setTitleTextAppearance(R.style.ToolbarTitleSpaced)
            toolbar.setTitleTextColor(headerInk)
            toolbar.overflowIcon = getCompatDrawable(R.drawable.ic_more_horiz)?.mutate()?.apply {
                setTint(headerInk)
            }
            toolbar.popupTheme = if (sheetLight) {
                R.style.AppTheme_PaperPopupLight
            } else {
                R.style.AppTheme_PaperPopupDark
            }
            toolbar.post {
                val actionMenu = toolbar.children.firstOrNull { it is ActionMenuView }
                (actionMenu?.layoutParams as? Toolbar.LayoutParams)?.let { lp ->
                    lp.gravity = Gravity.END or Gravity.CENTER_VERTICAL
                    actionMenu.layoutParams = lp
                }
            }
        }
        contentSearchView?.let { sv ->
            val fieldBg = if (sheetLight) {
                ColorUtils.blendColors(sheetSurface, Color.BLACK, 0.055f)
            } else {
                ColorUtils.blendColors(sheetSurface, Color.WHITE, 0.08f)
            }
            (sv.background?.mutate() as? GradientDrawable)?.setColor(fieldBg)
            sv.applyTint(primaryInk, !sheetLight)
            sv.findViewById<ImageView>(androidx.appcompat.R.id.search_mag_icon)?.setColorFilter(headerInk)
            sv.findViewById<ImageView>(androidx.appcompat.R.id.search_close_btn)?.apply {
                clearColorFilter()
                setImageResource(R.drawable.ic_close_circle)
            }
        }
    }

    private fun initEmbeddedSearchView() {
        val toolbar = binding.titleBar.toolbar
        val inflated = layoutInflater.inflate(R.layout.view_search, toolbar, false) as SearchView
        inflated.visibility = View.GONE
        inflated.layoutParams = Toolbar.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            resources.displayMetrics.density.let { (38 * it).toInt() }
        ).apply {
            gravity = Gravity.CENTER_VERTICAL
            marginStart = (16 * resources.displayMetrics.density).toInt()
            marginEnd = (2 * resources.displayMetrics.density).toInt()
        }
        val primaryInk = getPrimaryTextColor(sheetLight)
        val secondaryInk = getSecondaryTextColor(sheetLight)
        val fieldBg = if (sheetLight) {
            ColorUtils.blendColors(sheetSurface, Color.BLACK, 0.055f)
        } else {
            ColorUtils.blendColors(sheetSurface, Color.WHITE, 0.08f)
        }
        (inflated.background?.mutate() as? GradientDrawable)?.setColor(fieldBg)
        inflated.applyTint(primaryInk, !sheetLight)
        inflated.findViewById<ImageView>(androidx.appcompat.R.id.search_mag_icon)?.setColorFilter(secondaryInk)
        inflated.findViewById<ImageView>(androidx.appcompat.R.id.search_close_btn)?.apply {
            clearColorFilter()
            setImageResource(R.drawable.ic_close_circle)
        }
        inflated.isSubmitButtonEnabled = false
        inflated.queryHint = getString(R.string.search)
        inflated.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String): Boolean {
                searchFragment?.startContentSearch(query.trim())
                inflated.clearFocus()
                inflated.hideSoftInput()
                return true
            }

            override fun onQueryTextChange(newText: String): Boolean = false
        })
        toolbar.addView(inflated)
        contentSearchView = inflated
    }

    private fun focusContentSearch() {
        contentSearchView?.allViews?.forEach { v ->
            if (v is EditText) {
                v.requestFocus()
                v.showSoftInput()
                return
            }
        }
    }

    private fun upHeader(position: Int) {
        when (position) {
            TAB_SEARCH -> {
                binding.titleBar.title = ""
                binding.titleDivider.visibility = View.GONE
                contentSearchView?.visibility = View.VISIBLE
                val bookUrl = intent.getStringExtra("bookUrl")
                if (contentSearchView?.query.isNullOrBlank() && !bookUrl.isNullOrBlank()) {
                    SearchContentViewModel.getCache(bookUrl)?.query?.let { q ->
                        contentSearchView?.setQuery(q, false)
                    }
                }
            }

            TAB_BOOKMARK -> {
                contentSearchView?.visibility = View.GONE
                binding.titleDivider.visibility = View.VISIBLE
                binding.titleBar.title = getString(R.string.bookmark)
            }

            else -> {
                contentSearchView?.visibility = View.GONE
                binding.titleDivider.visibility = View.VISIBLE
                binding.titleBar.title = getString(R.string.chapter_list)
            }
        }
    }

    private fun updateMenuVisibility(position: Int) {
        val m = menu ?: return
        when (position) {
            TAB_SEARCH -> {
                m.findItem(R.id.menu_search)?.isVisible = false
                m.findItem(R.id.menu_log)?.isVisible = false
                m.setGroupVisible(R.id.menu_group_toc, false)
                m.setGroupVisible(R.id.menu_group_text, false)
                m.setGroupVisible(R.id.menu_group_bookmark, false)
                m.setGroupVisible(R.id.menu_group_search, true)
                m.findItem(R.id.menu_enable_regex)?.isChecked = SearchContentViewModel.regexReplace
            }

            TAB_BOOKMARK -> {
                m.findItem(R.id.menu_search)?.isVisible = true
                m.findItem(R.id.menu_log)?.isVisible = true
                m.setGroupVisible(R.id.menu_group_search, false)
                m.setGroupVisible(R.id.menu_group_bookmark, true)
                m.setGroupVisible(R.id.menu_group_toc, false)
                m.setGroupVisible(R.id.menu_group_text, false)
            }

            else -> {
                m.findItem(R.id.menu_search)?.isVisible = true
                m.findItem(R.id.menu_log)?.isVisible = true
                m.setGroupVisible(R.id.menu_group_search, false)
                m.setGroupVisible(R.id.menu_group_bookmark, false)
                m.setGroupVisible(R.id.menu_group_toc, true)
                m.setGroupVisible(R.id.menu_group_text, viewModel.bookData.value?.isLocalTxt == true)
            }
        }
    }

    override fun onCompatCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.book_toc, menu)
        this.menu = menu
        val search = menu.findItem(R.id.menu_search)
        search.setOnActionExpandListener(object : MenuItem.OnActionExpandListener {
            override fun onMenuItemActionExpand(item: MenuItem): Boolean {
                tocSearchView?.post {
                    tocSearchView?.isIconified = false
                    tocSearchView?.requestFocus()
                }
                return true
            }

            override fun onMenuItemActionCollapse(item: MenuItem): Boolean {
                viewModel.searchKey = ""
                if (binding.viewPager.currentItem == TAB_BOOKMARK) {
                    viewModel.startBookmarkSearch("")
                } else {
                    viewModel.startChapterListSearch("")
                }
                return true
            }
        })
        tocSearchView = (search.actionView as SearchView).apply {
            applyTint(primaryTextColor)
            maxWidth = resources.displayMetrics.widthPixels
            onActionViewCollapsed()
            setOnQueryTextListener(object : SearchView.OnQueryTextListener {
                override fun onQueryTextSubmit(query: String): Boolean {
                    viewModel.searchKey = query
                    return false
                }

                override fun onQueryTextChange(newText: String): Boolean {
                    viewModel.searchKey = newText
                    if (binding.viewPager.currentItem == TAB_BOOKMARK) {
                        viewModel.startBookmarkSearch(newText)
                    } else {
                        viewModel.startChapterListSearch(newText)
                    }
                    return false
                }
            })
            setOnQueryTextFocusChangeListener { _, hasFocus ->
                if (!hasFocus) {
                    tocSearchView?.isIconified = true
                }
            }
        }
        updateMenuVisibility(binding.viewPager.currentItem)
        return super.onCompatCreateOptionsMenu(menu)
    }

    override fun onMenuOpened(featureId: Int, menu: Menu): Boolean {
        updateMenuVisibility(binding.viewPager.currentItem)
        menu.findItem(R.id.menu_use_replace)?.isChecked =
            AppConfig.tocUiUseReplace
        menu.findItem(R.id.menu_load_word_count)?.isChecked =
            AppConfig.tocCountWords
        menu.findItem(R.id.menu_split_long_chapter)?.isChecked =
            viewModel.bookData.value?.getSplitLongChapter() == true
        menu.findItem(R.id.menu_enable_regex)?.isChecked =
            SearchContentViewModel.regexReplace
        return super.onMenuOpened(featureId, menu)
    }

    override fun onCompatOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.menu_search -> {
                item.expandActionView()
                return true
            }

            R.id.menu_toc_regex -> showDialogFragment(
                TxtTocRuleDialog(viewModel.bookData.value?.tocUrl)
            )

            R.id.menu_split_long_chapter -> {
                viewModel.bookData.value?.let { book ->
                    item.isChecked = !item.isChecked
                    book.setSplitLongChapter(item.isChecked)
                    upBookAndToc(book)
                }
            }

            R.id.menu_reverse_toc -> viewModel.reverseToc {
                viewModel.chapterListCallBack?.upChapterList(tocSearchView?.query?.toString())
                setResult(RESULT_OK, Intent().apply {
                    putExtra("index", it.durChapterIndex)
                    putExtra("chapterPos", 0)
                })
            }

            R.id.menu_use_replace -> {
                AppConfig.tocUiUseReplace = !item.isChecked
                viewModel.chapterListCallBack?.clearDisplayTitle()
                viewModel.chapterListCallBack?.upChapterList(tocSearchView?.query?.toString())
            }

            R.id.menu_load_word_count -> {
                AppConfig.tocCountWords = !item.isChecked
                viewModel.upChapterListAdapter()
            }

            R.id.menu_toc_text_size -> NumberPickerDialog(this)
                .setTitle(getString(R.string.toc_text_size))
                .setMinValue(10)
                .setMaxValue(30)
                .setValue(AppConfig.tocTextSize)
                .show {
                    AppConfig.tocTextSize = it
                    viewModel.upChapterListAdapter()
                }

            R.id.menu_bookmark_text_size -> NumberPickerDialog(this)
                .setTitle(getString(R.string.bookmark_text_size))
                .setMinValue(10)
                .setMaxValue(30)
                .setValue(AppConfig.bookmarkTextSize)
                .show {
                    AppConfig.bookmarkTextSize = it
                    viewModel.upBookmarkAdapter()
                }

            R.id.menu_enable_regex -> {
                SearchContentViewModel.regexReplace = !SearchContentViewModel.regexReplace
                item.isChecked = SearchContentViewModel.regexReplace
            }

            R.id.menu_search_text_size -> NumberPickerDialog(this)
                .setTitle(getString(R.string.search_content_text_size))
                .setMinValue(10)
                .setMaxValue(30)
                .setValue(AppConfig.searchContentTextSize)
                .show {
                    AppConfig.searchContentTextSize = it
                    searchFragment?.upAdapter()
                }

            R.id.menu_export_bookmark -> exportDir.launch {
                requestCode = 1
            }

            R.id.menu_export_md -> exportDir.launch {
                requestCode = 2
            }

            R.id.menu_log -> showDialogFragment<AppLogDialog>()
        }
        return super.onCompatOptionsItemSelected(item)
    }

    override fun onTocRegexDialogResult(tocRegex: String) {
        viewModel.bookData.value?.let { book ->
            if (!book.isLocalTxt) return
            book.tocUrl = tocRegex
            upBookAndToc(book)
        }
    }

    private fun upBookAndToc(book: Book) {
        waitDialog.show()
        viewModel.upBookTocRule(book) {
            waitDialog.dismiss()
            if (ReadBook.book == book) {
                if (it == null) {
                    ReadBook.upMsg(null)
                } else {
                    ReadBook.upMsg("LoadTocError:${it.localizedMessage}")
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private inner class TabFragmentPageAdapter :
        FragmentPagerAdapter(supportFragmentManager, BEHAVIOR_RESUME_ONLY_CURRENT_FRAGMENT) {

        override fun getItem(position: Int): Fragment {
            return when (position) {
                TAB_SEARCH -> SearchContentFragment().apply {
                    arguments = Bundle().apply {
                        putString("bookUrl", intent.getStringExtra("bookUrl"))
                        putString("searchWord", pendingSearchWord)
                    }
                    onQueryRestored = { query ->
                        if (query.isNotBlank()) {
                            contentSearchView?.post {
                                contentSearchView?.setQuery(query, false)
                                contentSearchView?.clearFocus()
                            }
                        }
                    }
                    onRequestFocusSearch = { focusContentSearch() }
                    searchFragment = this
                }

                TAB_BOOKMARK -> BookmarkFragment()
                else -> ChapterListFragment()
            }
        }

        override fun instantiateItem(container: ViewGroup, position: Int): Any {
            val item = super.instantiateItem(container, position)
            if (position == TAB_SEARCH && item is SearchContentFragment) {
                searchFragment = item
                item.onQueryRestored = { query ->
                    if (query.isNotBlank()) {
                        contentSearchView?.post {
                            contentSearchView?.setQuery(query, false)
                            contentSearchView?.clearFocus()
                        }
                    }
                }
                item.onRequestFocusSearch = { focusContentSearch() }
            }
            return item
        }

        override fun getCount(): Int = 3

        override fun getPageTitle(position: Int): CharSequence {
            return when (position) {
                TAB_SEARCH -> getString(R.string.search)
                TAB_BOOKMARK -> getString(R.string.bookmark)
                else -> getString(R.string.chapter_list)
            }
        }

    }

}
