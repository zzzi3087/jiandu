package io.legado.app.ui.book.searchContent

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.VMBaseFragment
import io.legado.app.constant.AppLog
import io.legado.app.constant.EventBus
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.databinding.FragmentSearchContentBinding
import io.legado.app.help.IntentData
import io.legado.app.help.book.BookHelp
import io.legado.app.help.book.isLocal
import io.legado.app.model.ReadBookPages
import io.legado.app.ui.widget.recycler.UpLinearLayoutManager
import io.legado.app.utils.gone
import io.legado.app.utils.invisible
import io.legado.app.utils.observeEvent
import io.legado.app.utils.postEvent
import io.legado.app.utils.viewbindingdelegate.viewBinding
import io.legado.app.utils.visible
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Dispatchers.Main
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SearchContentFragment :
    VMBaseFragment<SearchContentViewModel>(R.layout.fragment_search_content),
    SearchContentAdapter.Callback {

    override val viewModel by viewModels<SearchContentViewModel>()
    private val binding by viewBinding(FragmentSearchContentBinding::bind)
    private val adapter by lazy { SearchContentAdapter(requireContext(), this) }
    private val mLayoutManager by lazy { UpLinearLayoutManager(requireContext()) }
    private var durChapterIndex = 0
    private var searchJob: Job? = null
    private var initJob: Job? = null

    var onQueryRestored: ((String) -> Unit)? = null
    var onRequestFocusSearch: (() -> Unit)? = null

    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        val bookUrl = arguments?.getString("bookUrl")
            ?: activity?.intent?.getStringExtra("bookUrl")
            ?: return
        val cached = SearchContentViewModel.getCache(bookUrl)
        val explicitWord = arguments?.getString("searchWord")?.takeIf { it.isNotBlank() }
            ?: activity?.intent?.getStringExtra("searchWord")?.takeIf { it.isNotBlank() }
        val searchResultList = IntentData.get<List<SearchResult>>("searchResultList")
            ?: cached?.takeIf { explicitWord == null || explicitWord == it.query }?.results
        val position = if (cached != null && (explicitWord == null || explicitWord == cached.query)) {
            cached.scrollPosition
        } else {
            activity?.intent?.getIntExtra("searchResultIndex", 0) ?: 0
        }
        binding.recyclerView.layoutManager = mLayoutManager
        binding.recyclerView.adapter = adapter
        binding.tvCurrentSearchInfo.setOnClickListener {
            onRequestFocusSearch?.invoke()
        }
        binding.fbStop.setOnClickListener {
            searchJob?.cancel()
        }
        ReadBookPages.prepare()
        viewLifecycleOwner.lifecycleScope.launch {
            ReadBookPages.state.collect {
                if (it.index != null) {
                    adapter.notifyItemRangeChanged(0, adapter.itemCount, true)
                }
            }
        }
        viewModel.initBook(bookUrl) {
            if (searchResultList != null) {
                val queryToShow = explicitWord ?: cached?.query
                    ?: searchResultList.firstOrNull()?.query.orEmpty()
                viewModel.lastQuery = queryToShow
                onQueryRestored?.invoke(queryToShow)
                viewModel.searchResultList.clear()
                viewModel.searchResultList.addAll(searchResultList)
                viewModel.searchResultCounts = searchResultList.size
                adapter.setItems(searchResultList)
                binding.recyclerView.scrollToPosition(position)
            }
            initBook(submitWord = explicitWord?.takeIf { it != cached?.query })
        }
    }

    override fun onPause() {
        super.onPause()
        if (viewModel.bookUrl.isNotBlank() && viewModel.searchResultList.isNotEmpty()) {
            val firstPos = mLayoutManager.findFirstVisibleItemPosition().coerceAtLeast(0)
            SearchContentViewModel.updateCacheScroll(viewModel.bookUrl, firstPos)
        }
    }

    @SuppressLint("SetTextI18n")
    private fun initBook(submitWord: String?) {
        binding.tvCurrentSearchInfo.text =
            getString(R.string.search_content_size) + ": ${viewModel.searchResultCounts}"
        binding.llSearchBaseInfo.visibility =
            if (viewModel.searchResultCounts > 0) View.VISIBLE else View.GONE
        viewModel.book?.let {
            initCacheFileNames(it)
            durChapterIndex = it.durChapterIndex
            if (!submitWord.isNullOrBlank()) {
                onQueryRestored?.invoke(submitWord)
                startContentSearch(submitWord)
            }
        }
    }

    private fun initCacheFileNames(book: Book) {
        initJob = viewLifecycleOwner.lifecycleScope.launch {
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
                }
            }
        }
    }

    fun upAdapter() {
        adapter.notifyItemRangeChanged(0, adapter.itemCount, true)
    }

    @SuppressLint("SetTextI18n")
    fun startContentSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        searchJob?.cancel()
        adapter.clearItems()
        viewModel.searchResultList.clear()
        viewModel.searchResultCounts = 0
        viewModel.lastQuery = trimmed
        binding.llSearchBaseInfo.visibility = View.GONE
        binding.refreshProgressBar.visible()
        binding.refreshProgressBar.isAutoLoading = true
        binding.fbStop.visible()
        searchJob = viewLifecycleOwner.lifecycleScope.launch(IO) {
            initJob?.join()
            kotlin.runCatching {
                appDb.bookChapterDao.getChapterList(viewModel.bookUrl).forEach { bookChapter ->
                    ensureActive()
                    val searchResults = if (isLocalBook
                        || viewModel.cacheChapterNames.contains(bookChapter.getFileName())
                    ) {
                        viewModel.searchChapter(trimmed, bookChapter)
                    } else {
                        return@forEach
                    }
                    ensureActive()
                    if (searchResults.isNotEmpty()) {
                        withContext(Main) {
                            viewModel.searchResultList.addAll(searchResults)
                            binding.llSearchBaseInfo.visibility = View.VISIBLE
                            binding.tvCurrentSearchInfo.text =
                                getString(R.string.search_content_size) + ": ${viewModel.searchResultCounts}"
                            adapter.addItems(searchResults)
                        }
                    }
                }
                if (viewModel.searchResultCounts == 0) {
                    val noSearchResult =
                        SearchResult(resultText = getString(R.string.search_content_empty))
                    withContext(Main) {
                        adapter.addItem(noSearchResult)
                    }
                }
                val snapshot = withContext(Main) { viewModel.searchResultList.toList() }
                SearchContentViewModel.saveCache(
                    viewModel.bookUrl,
                    trimmed,
                    snapshot,
                    viewModel.searchResultCounts
                )
            }.onFailure {
                AppLog.put("全文搜索出错\n${it.localizedMessage}", it)
            }
            withContext(Main) {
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
        val key = System.currentTimeMillis()
        IntentData.put("searchResult$key", searchResult)
        IntentData.put("searchResultList$key", viewModel.searchResultList)
        activity?.run {
            setResult(Activity.RESULT_OK, Intent().apply {
                putExtra("index", searchResult.chapterIndex)
                putExtra("chapterPos", 0)
                putExtra("chapterChanged", true)
                putExtra("key", key)
                putExtra("searchIndex", index)
            })
            finish()
        }
    }

    override fun durChapterIndex(): Int = durChapterIndex

    override fun bookUrl(): String? = viewModel.bookUrl
}
