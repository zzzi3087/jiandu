@file:Suppress("DEPRECATION")

package io.legado.app.ui.book.toc

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import androidx.activity.viewModels
import androidx.appcompat.widget.SearchView
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentPagerAdapter
import androidx.viewpager.widget.ViewPager
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.constant.Theme
import io.legado.app.data.entities.Book
import io.legado.app.databinding.ActivityChapterListBinding
import io.legado.app.help.IntentData
import io.legado.app.help.book.isLocalTxt
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.model.ReadBook
import io.legado.app.ui.about.AppLogDialog
import io.legado.app.ui.book.searchContent.SearchContentActivity
import io.legado.app.ui.book.searchContent.SearchResult
import io.legado.app.ui.book.toc.rule.TxtTocRuleDialog
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.widget.dialog.WaitDialog
import io.legado.app.ui.widget.number.NumberPickerDialog
import io.legado.app.utils.StartActivityContract
import io.legado.app.utils.applyTint
import io.legado.app.utils.getCompatColor
import io.legado.app.utils.getCompatDrawable
import io.legado.app.utils.setOnApplyWindowInsetsListenerCompat
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.viewbindingdelegate.viewBinding

/**
 * 目录
 */
class TocActivity : VMBaseActivity<ActivityChapterListBinding, TocViewModel>(
    theme = Theme.Transparent,
    imageBg = false
), TxtTocRuleDialog.CallBack {

    override val binding by viewBinding(ActivityChapterListBinding::inflate)
    override val viewModel by viewModels<TocViewModel>()

    private var menu: Menu? = null
    private var searchView: SearchView? = null
    private var switchingTab = false
    private val waitDialog by lazy { WaitDialog(this) }
    private val exportDir = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            when (it.requestCode) {
                1 -> viewModel.saveBookmark(uri)
                2 -> viewModel.saveBookmarkMd(uri)
            }
        }
    }
    private val searchContentActivity =
        registerForActivityResult(StartActivityContract(SearchContentActivity::class.java)) {
            val data = it.data
            if (it.resultCode == RESULT_CANCELED && data?.getBooleanExtra("closeToReader", false) == true) {
                finish()
                return@registerForActivityResult
            }
            if (it.resultCode != RESULT_OK || data == null) return@registerForActivityResult
            val switchToTab = data.getIntExtra("switchToTab", -1)
            if (switchToTab in 0..1) {
                binding.viewPager.setCurrentItem(switchToTab, false)
                binding.segmentBar.select(switchToTab)
                upTitle(switchToTab)
                return@registerForActivityResult
            }
            val key = data.getLongExtra("key", -1L)
            val searchResult = IntentData.get<SearchResult>("searchResult$key")
            setResult(RESULT_OK, Intent().apply {
                putExtra("index", searchResult?.chapterIndex ?: 0)
                putExtra("chapterPos", 0)
                putExtra("chapterChanged", true)
                if (searchResult != null) {
                    putExtra("key", key)
                    putExtra("searchIndex", data.getIntExtra("index", 0))
                }
            })
            finish()
        }

    override fun initTheme() {
        super.initTheme()
        setTheme(R.style.AppTheme_Transparent)
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    }

    override fun finish() {
        super.finish()
        if (switchingTab) {
            overridePendingTransition(R.anim.anim_none, R.anim.anim_none)
        } else {
            overridePendingTransition(R.anim.anim_none, R.anim.sheet_out_right)
        }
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
            val navBarBottom = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            (v.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
                val targetTop = statusBarTop + initialTopMargin
                val targetBottom = navBarBottom + initialBottomMargin
                if (lp.topMargin != targetTop || lp.bottomMargin != targetBottom) {
                    lp.topMargin = targetTop
                    lp.bottomMargin = targetBottom
                    v.layoutParams = lp
                }
            }
            insets
        }
        binding.titleBar.apply {
            setBackgroundColor(Color.TRANSPARENT)
            elevation = 0f
            titleStartAligned = true
            showBottomDivider = false
            setTitleTextAppearance(R.style.ToolbarTitleSpaced)
            val headerInk = getCompatColor(R.color.headerText)
            toolbar.setTitleTextColor(headerInk)
            toolbar.overflowIcon = getCompatDrawable(R.drawable.ic_more_horiz)?.mutate()?.apply {
                setTint(headerInk)
            }
        }
        val initialTab = intent.getIntExtra("initialTab", 0).coerceIn(0, 1)
        binding.viewPager.adapter = TabFragmentPageAdapter()
        binding.viewPager.addOnPageChangeListener(object : ViewPager.SimpleOnPageChangeListener() {
            override fun onPageSelected(position: Int) {
                binding.segmentBar.select(position)
                upTitle(position)
            }
        })
        if (initialTab != 0) {
            binding.viewPager.setCurrentItem(initialTab, false)
            binding.segmentBar.select(initialTab)
        }
        binding.segmentBar.onSegmentClick = { index ->
            if (index == 2) {
                binding.segmentBar.select(binding.viewPager.currentItem)
                openSearchContent()
            } else {
                binding.viewPager.currentItem = index
            }
        }
        upTitle(initialTab)
        viewModel.bookData.observe(this) {
            menu?.setGroupVisible(R.id.menu_group_text, it.isLocalTxt)
        }
        intent.getStringExtra("bookUrl")?.let {
            viewModel.initBook(it)
        }
    }

    private fun upTitle(position: Int) {
        binding.titleBar.title = getString(
            if (position == 1) R.string.bookmark else R.string.chapter_list
        )
    }

    private fun openSearchContent() {
        val bookUrl = viewModel.bookData.value?.bookUrl
            ?: intent.getStringExtra("bookUrl")
            ?: return
        searchContentActivity.launch {
            putExtra("bookUrl", bookUrl)
            putExtra("fromToc", true)
            putExtra("noEnterAnim", true)
        }
    }

    override fun onCompatCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.book_toc, menu)
        this.menu = menu
        val search = menu.findItem(R.id.menu_search)
        search.setOnActionExpandListener(object : MenuItem.OnActionExpandListener {
            override fun onMenuItemActionExpand(item: MenuItem): Boolean {
                searchView?.post {
                    searchView?.isIconified = false
                    searchView?.requestFocus()
                }
                return true
            }

            override fun onMenuItemActionCollapse(item: MenuItem): Boolean {
                viewModel.searchKey = ""
                if (binding.viewPager.currentItem == 1) {
                    viewModel.startBookmarkSearch("")
                } else {
                    viewModel.startChapterListSearch("")
                }
                return true
            }
        })
        searchView = (search.actionView as SearchView).apply {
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
                    if (binding.viewPager.currentItem == 1) {
                        viewModel.startBookmarkSearch(newText)
                    } else {
                        viewModel.startChapterListSearch(newText)
                    }
                    return false
                }
            })
            setOnQueryTextFocusChangeListener { _, hasFocus ->
                if (!hasFocus) {
                    searchView?.isIconified = true
                }
            }
        }
        return super.onCompatCreateOptionsMenu(menu)
    }

    override fun onMenuOpened(featureId: Int, menu: Menu): Boolean {
        if (binding.viewPager.currentItem == 1) {
            menu.setGroupVisible(R.id.menu_group_bookmark, true)
            menu.setGroupVisible(R.id.menu_group_toc, false)
            menu.setGroupVisible(R.id.menu_group_text, false)
        } else {
            menu.setGroupVisible(R.id.menu_group_bookmark, false)
            menu.setGroupVisible(R.id.menu_group_toc, true)
            menu.setGroupVisible(R.id.menu_group_text, viewModel.bookData.value?.isLocalTxt == true)
        }
        menu.findItem(R.id.menu_use_replace)?.isChecked =
            AppConfig.tocUiUseReplace
        menu.findItem(R.id.menu_load_word_count)?.isChecked =
            AppConfig.tocCountWords
        menu.findItem(R.id.menu_split_long_chapter)?.isChecked =
            viewModel.bookData.value?.getSplitLongChapter() == true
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
                viewModel.chapterListCallBack?.upChapterList(searchView?.query?.toString())
                setResult(RESULT_OK, Intent().apply {
                    putExtra("index", it.durChapterIndex)
                    putExtra("chapterPos", 0)
                })
            }

            R.id.menu_use_replace -> {
                AppConfig.tocUiUseReplace = !item.isChecked
                viewModel.chapterListCallBack?.clearDisplayTitle()
                viewModel.chapterListCallBack?.upChapterList(searchView?.query?.toString())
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
                1 -> BookmarkFragment()
                else -> ChapterListFragment()
            }
        }

        override fun getCount(): Int {
            return 2
        }

        override fun getPageTitle(position: Int): CharSequence {
            return when (position) {
                1 -> getString(R.string.bookmark)
                else -> getString(R.string.chapter_list)
            }
        }

    }

}
