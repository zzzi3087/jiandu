package io.legado.app.ui.book.searchContent

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import android.widget.EditText
import android.widget.ImageView
import androidx.activity.viewModels
import androidx.appcompat.widget.SearchView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.allViews
import androidx.core.view.children
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.constant.AppLog
import io.legado.app.constant.Theme
import io.legado.app.constant.EventBus
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.databinding.ActivitySearchContentBinding
import io.legado.app.help.IntentData
import io.legado.app.help.book.BookHelp
import io.legado.app.help.book.isLocal
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.bottomBackground
import io.legado.app.lib.theme.getPrimaryTextColor
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.model.ReadBookPages
import io.legado.app.ui.widget.number.NumberPickerDialog
import io.legado.app.ui.widget.recycler.UpLinearLayoutManager
import io.legado.app.utils.ColorUtils
import io.legado.app.utils.applyTint
import io.legado.app.utils.getCompatColor
import io.legado.app.utils.getCompatDrawable
import io.legado.app.utils.gone
import io.legado.app.utils.invisible
import io.legado.app.utils.observeEvent
import io.legado.app.utils.postEvent
import io.legado.app.utils.setOnApplyWindowInsetsListenerCompat
import io.legado.app.utils.showSoftInput
import io.legado.app.utils.viewbindingdelegate.viewBinding
import io.legado.app.utils.visible
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


class SearchContentActivity :
    VMBaseActivity<ActivitySearchContentBinding, SearchContentViewModel>(
        theme = Theme.Transparent,
        imageBg = false
    ),
    SearchContentAdapter.Callback {

    override val binding by viewBinding(ActivitySearchContentBinding::inflate)
    override val viewModel by viewModels<SearchContentViewModel>()
    private val adapter by lazy { SearchContentAdapter(this, this) }
    private val mLayoutManager by lazy { UpLinearLayoutManager(this) }
    private val searchView: SearchView by lazy {
        binding.titleBar.findViewById(R.id.search_view)
    }
    private var durChapterIndex = 0
    private var searchJob: Job? = null
    private var initJob: Job? = null
    private var switchingTab = false
    private var fromToc = false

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
        fromToc = intent.getBooleanExtra("fromToc", false)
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
        binding.sheetScrim.setOnClickListener {
            if (fromToc) {
                setResult(RESULT_CANCELED, Intent().putExtra("closeToReader", true))
            }
            finish()
        }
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
        binding.titleBar.apply {
            setBackgroundColor(Color.TRANSPARENT)
            elevation = 0f
            showBottomDivider = false
            val iconInk = getCompatColor(R.color.secondaryText)
            toolbar.overflowIcon = getCompatDrawable(R.drawable.ic_more_horiz)?.mutate()?.apply {
                setTint(iconInk)
            }
            toolbar.post {
                val actionMenu = toolbar.children.firstOrNull { it is androidx.appcompat.widget.ActionMenuView }
                (actionMenu?.layoutParams as? androidx.appcompat.widget.Toolbar.LayoutParams)?.let { lp ->
                    lp.gravity = android.view.Gravity.END or android.view.Gravity.CENTER_VERTICAL
                    actionMenu.layoutParams = lp
                }
            }
        }
        binding.segmentBar.select(2)
        binding.segmentBar.onSegmentClick = { index ->
            if (index != 2) {
                switchingTab = true
                setResult(RESULT_OK, Intent().putExtra("switchToTab", index))
                finish()
            }
        }
        val bookUrl = intent.getStringExtra("bookUrl") ?: return
        val cached = SearchContentViewModel.getCache(bookUrl)
        val explicitWord = intent.getStringExtra("searchWord")?.takeIf { it.isNotBlank() }
        val searchResultList = IntentData.get<List<SearchResult>>("searchResultList")
            ?: cached?.takeIf { explicitWord == null || explicitWord == it.query }?.results
        val position = if (cached != null && (explicitWord == null || explicitWord == cached.query)) {
            cached.scrollPosition
        } else {
            intent.getIntExtra("searchResultIndex", 0)
        }
        val shouldAutoFocus = searchResultList == null && explicitWord == null
        initSearchView(shouldAutoFocus)
        initRecyclerView()
        initView()
        ReadBookPages.prepare()
        lifecycleScope.launch {
            ReadBookPages.state.collect {
                if (it.index != null) {
                    adapter.notifyItemRangeChanged(0, adapter.itemCount, true)
                }
            }
        }
        viewModel.initBook(bookUrl) {
            if (searchResultList != null) {
                val queryToShow = explicitWord ?: cached?.query ?: searchResultList.firstOrNull()?.query.orEmpty()
                viewModel.lastQuery = queryToShow
                searchView.setQuery(queryToShow, false)
                searchView.clearFocus()
                initSearchResultList(searchResultList, position)
            }
            initBook(submit = explicitWord != null && explicitWord != cached?.query)
        }
    }

    override fun onPause() {
        super.onPause()
        if (viewModel.bookUrl.isNotBlank() && viewModel.searchResultList.isNotEmpty()) {
            val firstPos = mLayoutManager.findFirstVisibleItemPosition().coerceAtLeast(0)
            SearchContentViewModel.updateCacheScroll(viewModel.bookUrl, firstPos)
        }
    }

    override fun onCompatCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.content_search, menu)
        return super.onCompatCreateOptionsMenu(menu)
    }

    override fun onMenuOpened(featureId: Int, menu: Menu): Boolean {
        menu.findItem(R.id.menu_enable_regex)?.isChecked = SearchContentViewModel.regexReplace
        return super.onMenuOpened(featureId, menu)
    }

    override fun onCompatOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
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
                    adapter.notifyItemRangeChanged(0, adapter.itemCount, true)
                }
        }
        return super.onCompatOptionsItemSelected(item)
    }

    private fun initSearchResultList(list: List<SearchResult>?, position: Int) {
        list ?: return
        viewModel.searchResultList.addAll(list)
        viewModel.searchResultCounts = list.size
        adapter.setItems(list)
        binding.recyclerView.scrollToPosition(position)
    }

    private fun initSearchView(requestFocus: Boolean) {
        searchView.applyTint(primaryTextColor)
        searchView.findViewById<ImageView>(androidx.appcompat.R.id.search_mag_icon)?.apply {
            setColorFilter(secondaryTextColor)
        }
        searchView.findViewById<ImageView>(androidx.appcompat.R.id.search_close_btn)?.apply {
            clearColorFilter()
            setImageResource(R.drawable.ic_close_circle)
        }
        searchView.isSubmitButtonEnabled = false
        searchView.queryHint = getString(R.string.search)
        if (requestFocus) searchView.isIconified = false
        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String): Boolean {
                startContentSearch(query.trim())
                searchView.clearFocus()
                return false
            }

            override fun onQueryTextChange(newText: String): Boolean {
                return false
            }
        })
    }

    private fun initRecyclerView() {
        binding.recyclerView.layoutManager = mLayoutManager
        binding.recyclerView.adapter = adapter
    }

    private fun initView() {
        binding.ivSearchContentTop.setOnClickListener {
            mLayoutManager.scrollToPositionWithOffset(0, 0)
        }
        binding.ivSearchContentBottom.setOnClickListener {
            if (adapter.itemCount > 0) {
                mLayoutManager.scrollToPositionWithOffset(adapter.itemCount - 1, 0)
            }
        }
        binding.tvCurrentSearchInfo.setOnClickListener {
            searchView.allViews.forEach { view ->
                if (view is EditText) {
                    view.showSoftInput()
                    return@setOnClickListener
                }
            }
        }
        binding.fbStop.setOnClickListener {
            searchJob?.cancel()
        }
    }

    @SuppressLint("SetTextI18n")
    private fun initBook(submit: Boolean = true) {
        binding.tvCurrentSearchInfo.text =
            this.getString(R.string.search_content_size) + ": ${viewModel.searchResultCounts}"
        binding.llSearchBaseInfo.visibility =
            if (viewModel.searchResultCounts > 0) android.view.View.VISIBLE else android.view.View.GONE
        viewModel.book?.let {
            initCacheFileNames(it)
            durChapterIndex = it.durChapterIndex
            if (submit) {
                intent.getStringExtra("searchWord")?.takeIf { w -> w.isNotBlank() }?.let { searchWord ->
                    searchView.setQuery(searchWord, true)
                }
            }
        }
    }

    private fun initCacheFileNames(book: Book) {
        initJob = lifecycleScope.launch {
            withContext(IO) {
                viewModel.cacheChapterNames.addAll(BookHelp.getChapterFiles(book))
            }
            adapter.notifyItemRangeChanged(0, adapter.itemCount, true)
        }
    }

    override fun observeLiveBus() {
        observeEvent<Pair<Book, BookChapter>>(EventBus.SAVE_CONTENT) { (book, chapter) ->
            viewModel.book?.bookUrl?.let { bookUrl ->
                if (book.bookUrl == bookUrl) {
                    viewModel.cacheChapterNames.add(chapter.getFileName())
                    adapter.notifyItemChanged(chapter.index, true)
                }
            }
        }
    }

    @SuppressLint("SetTextI18n")
    fun startContentSearch(query: String) {
        // 按章节搜索内容
        if (query.isBlank()) return
        searchJob?.cancel()
        adapter.clearItems()
        viewModel.searchResultList.clear()
        viewModel.searchResultCounts = 0
        viewModel.lastQuery = query
        binding.llSearchBaseInfo.visibility = android.view.View.GONE
        binding.refreshProgressBar.visible()
        binding.refreshProgressBar.isAutoLoading = true
        binding.fbStop.visible()
        searchJob = lifecycleScope.launch(IO) {
            initJob?.join()
            kotlin.runCatching {
                appDb.bookChapterDao.getChapterList(viewModel.bookUrl).forEach { bookChapter ->
                    ensureActive()
                    val searchResults = if (isLocalBook
                        || viewModel.cacheChapterNames.contains(bookChapter.getFileName())
                    ) {
                        viewModel.searchChapter(query, bookChapter)
                    } else {
                        return@forEach
                    }
                    ensureActive()
                    if (searchResults.isNotEmpty()) {
                        viewModel.searchResultList.addAll(searchResults)
                        binding.tvCurrentSearchInfo.post {
                            binding.llSearchBaseInfo.visibility = android.view.View.VISIBLE
                            binding.tvCurrentSearchInfo.text =
                                this@SearchContentActivity.getString(R.string.search_content_size) + ": ${viewModel.searchResultCounts}"
                            adapter.addItems(searchResults)
                        }
                    }
                }
                if (viewModel.searchResultCounts == 0) {
                    val noSearchResult =
                        SearchResult(resultText = getString(R.string.search_content_empty))
                    binding.tvCurrentSearchInfo.post {
                        adapter.addItem(noSearchResult)
                    }
                }
                SearchContentViewModel.saveCache(
                    viewModel.bookUrl,
                    query,
                    viewModel.searchResultList,
                    viewModel.searchResultCounts
                )
            }.onFailure {
                AppLog.put("全文搜索出错\n${it.localizedMessage}", it)
            }
            binding.tvCurrentSearchInfo.post {
                binding.fbStop.invisible()
                binding.refreshProgressBar.isAutoLoading = false
                binding.refreshProgressBar.gone()
            }
        }
    }

    private val isLocalBook: Boolean
        get() = viewModel.book?.isLocal == true

    override fun openSearchResult(searchResult: SearchResult, index: Int) {
        searchJob?.cancel()
        postEvent(EventBus.SEARCH_RESULT, viewModel.searchResultList as List<SearchResult>)
        val searchData = Intent()
        val key = System.currentTimeMillis()
        IntentData.put("searchResult$key", searchResult)
        IntentData.put("searchResultList$key", viewModel.searchResultList)
        searchData.putExtra("key", key)
        searchData.putExtra("index", index)
        setResult(RESULT_OK, searchData)
        finish()
    }

    override fun durChapterIndex(): Int {
        return durChapterIndex
    }

    override fun bookUrl(): String? {
        return viewModel.bookUrl
    }

}