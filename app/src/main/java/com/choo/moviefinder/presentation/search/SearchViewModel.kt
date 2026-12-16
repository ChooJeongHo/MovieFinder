package com.choo.moviefinder.presentation.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.choo.moviefinder.core.util.ErrorMessageProvider
import com.choo.moviefinder.core.util.ErrorType
import com.choo.moviefinder.core.util.WhileSubscribed5s
import com.choo.moviefinder.core.util.getEnum
import com.choo.moviefinder.core.util.getEnumOrNull
import com.choo.moviefinder.core.util.suspendRunCatching
import com.choo.moviefinder.domain.model.Genre
import com.choo.moviefinder.domain.model.KoreanRatingGrade
import com.choo.moviefinder.domain.model.Movie
import com.choo.moviefinder.domain.model.PersonSearchItem
import com.choo.moviefinder.domain.usecase.ClearSearchHistoryUseCase
import com.choo.moviefinder.domain.usecase.DeleteSearchQueryUseCase
import com.choo.moviefinder.domain.usecase.DiscoverMoviesUseCase
import com.choo.moviefinder.domain.usecase.FilterMoviesByKoreanRatingUseCase
import com.choo.moviefinder.domain.usecase.GetGenreListUseCase
import com.choo.moviefinder.domain.usecase.GetLocalizedTitleUseCase
import com.choo.moviefinder.domain.usecase.GetRecentSearchesUseCase
import com.choo.moviefinder.domain.usecase.GetWatchHistoryUseCase
import com.choo.moviefinder.domain.usecase.SaveSearchQueryUseCase
import com.choo.moviefinder.domain.usecase.SearchLocalMoviesUseCase
import com.choo.moviefinder.domain.usecase.SearchMoviesUseCase
import com.choo.moviefinder.domain.usecase.SearchPersonUseCase
import com.choo.moviefinder.presentation.adapter.MoviePagingAdapter.ViewMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
@Suppress("TooManyFunctions")
class SearchViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val searchMoviesUseCase: SearchMoviesUseCase,
    private val discoverMoviesUseCase: DiscoverMoviesUseCase,
    private val getGenreListUseCase: GetGenreListUseCase,
    private val getRecentSearchesUseCase: GetRecentSearchesUseCase,
    private val saveSearchQueryUseCase: SaveSearchQueryUseCase,
    private val deleteSearchQueryUseCase: DeleteSearchQueryUseCase,
    private val clearSearchHistoryUseCase: ClearSearchHistoryUseCase,
    private val searchPersonUseCase: SearchPersonUseCase,
    private val searchLocalMoviesUseCase: SearchLocalMoviesUseCase,
    private val filterMoviesByKoreanRatingUseCase: FilterMoviesByKoreanRatingUseCase,
    private val getLocalizedTitleUseCase: GetLocalizedTitleUseCase,
    getWatchHistoryUseCase: GetWatchHistoryUseCase
) : ViewModel() {

    private val _searchQuery = MutableStateFlow(savedStateHandle.get<String>(KEY_QUERY) ?: "")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedYear = MutableStateFlow(savedStateHandle.get<Int>(KEY_YEAR))
    val selectedYear: StateFlow<Int?> = _selectedYear.asStateFlow()

    private val _selectedGenres = MutableStateFlow(
        savedStateHandle.get<IntArray>(KEY_GENRES)?.toSet() ?: emptySet()
    )
    val selectedGenres: StateFlow<Set<Int>> = _selectedGenres.asStateFlow()

    private val _sortBy = MutableStateFlow(savedStateHandle.getEnum(KEY_SORT, SortOption.POPULARITY_DESC))
    val sortBy: StateFlow<SortOption> = _sortBy.asStateFlow()

    private val _viewMode = MutableStateFlow(savedStateHandle.getEnum(KEY_VIEW_MODE, ViewMode.GRID))
    val viewMode: StateFlow<ViewMode> = _viewMode.asStateFlow()

    private val _selectedRatingGrade =
        MutableStateFlow(savedStateHandle.getEnumOrNull<KoreanRatingGrade>(KEY_RATING_GRADE))
    val selectedRatingGrade: StateFlow<KoreanRatingGrade?> = _selectedRatingGrade.asStateFlow()

    private val _genres = MutableStateFlow<List<Genre>>(emptyList())
    val genres: StateFlow<List<Genre>> = _genres.asStateFlow()

    private val _genreLoadFailed = MutableStateFlow(false)

    private val _searchMode = MutableStateFlow(SearchMode.MOVIE)
    val searchMode: StateFlow<SearchMode> = _searchMode.asStateFlow()

    private val _personResults = MutableStateFlow<List<PersonSearchItem>>(emptyList())
    val personResults: StateFlow<List<PersonSearchItem>> = _personResults.asStateFlow()

    private val _personSearchQuery = MutableStateFlow("")

    private val _isPersonSearchLoading = MutableStateFlow(false)
    val isPersonSearchLoading: StateFlow<Boolean> = _isPersonSearchLoading.asStateFlow()

    private val _snackbarEvent = Channel<ErrorType>(Channel.CONFLATED)
    val snackbarEvent = _snackbarEvent.receiveAsFlow()

    private val _offlineResults = MutableStateFlow<List<Movie>>(emptyList())
    val offlineResults: StateFlow<List<Movie>> = _offlineResults.asStateFlow()

    val recentSearches = getRecentSearchesUseCase()
        .stateIn(viewModelScope, WhileSubscribed5s, emptyList())

    val watchHistory = getWatchHistoryUseCase()
        .map { it.take(WATCH_HISTORY_SUGGESTION_LIMIT) }
        .stateIn(viewModelScope, WhileSubscribed5s, emptyList())

    // 키보드 검색/최근 검색어 클릭 시 debounce 없이 즉시 검색
    private val _immediateSearch = MutableSharedFlow<SearchParams>(extraBufferCapacity = 1)

    // 타이핑 중 자동 검색: 300ms debounce
    // 명시적 검색 액션: 즉시 실행 (merge)
    // 두 경로가 같은 조건을 연달아 내보내면(칩 클릭, 300ms 안의 엔터, 자동 검색 뒤 엔터 등) 새 Pager가 두 번
    // 만들어져 목록 새로고침과 TMDB/KMRB 호출이 중복된다. distinctUntilChanged는 가지마다 따로 두면 가지 사이의
    // 중복을 못 막으므로 합류 지점(merge 뒤)에 한 번만 둔다. 검색어는 두 경로 모두 normalizeSearchQuery로
    // 정규화(앞뒤 공백 제거 + 연속 공백 한 칸)해서 비교한다("batman "과 "batman", "a  b"와 "a b"는 같은 검색).
    // 대가: 이미 같은 조건으로 검색한 뒤의 엔터는 재검색하지 않는다.
    @OptIn(FlowPreview::class)
    private val searchParams: Flow<SearchParams> = merge(
        combine(_searchQuery, _selectedYear, _selectedGenres, _sortBy) { query, year, genres, sort ->
            SearchParams(normalizeSearchQuery(query), year, genres, sort)
        }.debounce(SEARCH_DEBOUNCE_MS),
        _immediateSearch
    ).distinctUntilChanged()

    // 등급 필터는 cachedIn *앞*에 두고, 등급이 바뀌면 재검색한다(새 Pager). 필터를 cachedIn 뒤에 결합하면
    // 이미 2페이지 이상 로드된 base에 필터가 걸려 전부 걸러질 때 Paging이 이어 로드 힌트를 잃고 멈춘다
    // (PagingEmptyStateRegressionTest "two pages already loaded"). 새 Pager는 초기 로드 힌트부터 다시 시작한다.
    // 대가: 등급 변경마다 TMDB 재검색(KMRB 등급은 Room 캐시라 재조회 비용 작음).
    // filter가 combine 뒤라서 검색어가 빈 상태의 등급 변경은 재검색을 일으키지 않는다.
    @OptIn(ExperimentalCoroutinesApi::class)
    val searchResults: Flow<PagingData<Movie>> =
        combine(searchParams, _selectedRatingGrade) { params, grade -> params to grade }
            .filter { (params, _) -> params.query.isNotBlank() || params.genres.isNotEmpty() }
            .flatMapLatest { (params, grade) ->
                val results = if (params.query.isNotBlank()) {
                    searchMoviesUseCase(params.query, params.year)
                } else {
                    discoverMoviesUseCase(params.genres, params.sort.apiValue, params.year)
                }
                results.map { filterMoviesByKoreanRatingUseCase(it, grade) }
            }
            .cachedIn(viewModelScope)

    init {
        loadGenres()
        collectPersonSearchQuery()
    }

    // 검색 결과 목록(title)은 KMRB 필터 매칭 때문에 ko-KR로 고정이라, 앱 언어가 다르면 화면에 컴포즈된
    // 카드만 표시 제목을 지연 조회한다. 필터 경로는 전혀 건드리지 않아 필터 지연에 영향이 없다.
    fun peekDisplayTitle(movie: Movie): String = getLocalizedTitleUseCase.peek(movie.id, movie.title)

    suspend fun resolveDisplayTitle(movie: Movie): String = getLocalizedTitleUseCase(movie.id, movie.title)

    // 배우 검색 쿼리를 300ms debounce 후 API 호출 (flatMapLatest로 새 쿼리가 인플라이트 호출을 취소)
    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    private fun collectPersonSearchQuery() {
        viewModelScope.launch {
            _personSearchQuery
                .debounce(SEARCH_DEBOUNCE_MS)
                .distinctUntilChanged()
                .flatMapLatest { query ->
                    flow {
                        val normalized = normalizeSearchQuery(query)
                        if (normalized.isBlank()) {
                            emit(Result.success<List<PersonSearchItem>>(emptyList()))
                            return@flow
                        }
                        emit(Result.success(null)) // loading sentinel
                        try {
                            emit(Result.success(searchPersonUseCase(normalized)))
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Timber.w(e, "배우 검색 실패, 검색어: $normalized")
                            emit(Result.failure(e))
                        }
                    }
                }
                .collect { result ->
                    // 모드가 변경된 경우 배우 검색 결과를 무시한다 (PERSON → MOVIE 전환 후 인플라이트 응답 블리드 방지)
                    if (_searchMode.value != SearchMode.PERSON) return@collect
                    when {
                        result.isFailure -> {
                            _personResults.value = emptyList()
                            _isPersonSearchLoading.value = false
                            val error = result.exceptionOrNull() ?: Exception("Unknown error")
                            _snackbarEvent.trySend(ErrorMessageProvider.getErrorType(error))
                        }
                        result.getOrNull() == null -> {
                            _isPersonSearchLoading.value = true
                        }
                        else -> {
                            _personResults.value = result.getOrNull() ?: return@collect
                            _isPersonSearchLoading.value = false
                        }
                    }
                }
        }
    }

    // TMDB API에서 장르 목록을 로드하여 StateFlow 갱신
    private fun loadGenres() {
        viewModelScope.launch {
            suspendRunCatching {
                _genres.value = getGenreListUseCase()
                _genreLoadFailed.value = false
            }.onFailure { e ->
                _genreLoadFailed.value = true
                Timber.w(e, "장르 목록 로드 실패")
            }
        }
    }

    fun retryLoadGenres() {
        if (_genreLoadFailed.value) loadGenres()
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
        savedStateHandle[KEY_QUERY] = query
    }

    fun onYearSelected(year: Int?) {
        _selectedYear.value = year
        savedStateHandle[KEY_YEAR] = year
    }

    fun onGenresSelected(genreIds: Set<Int>) {
        _selectedGenres.value = genreIds
        savedStateHandle[KEY_GENRES] = genreIds.toIntArray()
    }

    fun onSortSelected(sort: SortOption) {
        _sortBy.value = sort
        savedStateHandle[KEY_SORT] = sort.name
    }

    fun onRatingGradeSelected(grade: KoreanRatingGrade?) {
        _selectedRatingGrade.value = grade
        savedStateHandle[KEY_RATING_GRADE] = grade?.name
    }

    fun onSearch(query: String) {
        val normalized = normalizeSearchQuery(query)
        if (normalized.isBlank()) return
        viewModelScope.launch {
            saveSearchQueryUseCase(normalized)
        }
        _immediateSearch.tryEmit(
            SearchParams(normalized, _selectedYear.value, _selectedGenres.value, _sortBy.value)
        )
    }

    fun toggleViewMode() {
        val newMode = if (_viewMode.value == ViewMode.GRID) ViewMode.LIST else ViewMode.GRID
        _viewMode.value = newMode
        savedStateHandle[KEY_VIEW_MODE] = newMode.name
    }

    fun onDiscoverWithFilters() {
        if (_selectedGenres.value.isEmpty()) return
        _immediateSearch.tryEmit(
            SearchParams("", _selectedYear.value, _selectedGenres.value, _sortBy.value)
        )
    }

    fun onDeleteRecentSearch(query: String) {
        viewModelScope.launch {
            deleteSearchQueryUseCase(query)
        }
    }

    fun onClearSearchHistory() {
        viewModelScope.launch {
            clearSearchHistoryUseCase()
        }
    }

    fun toggleSearchMode() {
        _searchMode.value = when (_searchMode.value) {
            SearchMode.MOVIE -> SearchMode.PERSON
            SearchMode.PERSON -> SearchMode.MOVIE
        }
        _personSearchQuery.value = ""
        _personResults.value = emptyList()
        _isPersonSearchLoading.value = false
    }

    fun onPersonSearch(query: String) {
        _personSearchQuery.value = query
    }

    fun searchOffline(query: String) {
        if (query.isBlank()) {
            _offlineResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            try {
                _offlineResults.value = searchLocalMoviesUseCase(query)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "로컬 오프라인 검색 실패, 검색어: $query")
                _offlineResults.value = emptyList()
            }
        }
    }

    fun clearOfflineResults() {
        _offlineResults.value = emptyList()
    }

    private data class SearchParams(
        val query: String,
        val year: Int?,
        val genres: Set<Int>,
        val sort: SortOption
    )

    companion object {
        private const val KEY_QUERY = "search_query"
        private const val KEY_YEAR = "selected_year"
        private const val KEY_GENRES = "selected_genres"
        private const val KEY_SORT = "selected_sort"
        private const val KEY_VIEW_MODE = "view_mode"
        private const val KEY_RATING_GRADE = "selected_rating_grade"
        private const val SEARCH_DEBOUNCE_MS = 300L
        private const val WATCH_HISTORY_SUGGESTION_LIMIT = 3
    }
}

// 검색어 정규화: 앞뒤 공백을 지우고 연속 공백을 한 칸으로 합친다. 검색 기록에 저장되는 값과 TMDB로 나가는 값이
// 갈라지지 않도록(#68) 모든 검색 진입점이 이 함수를 거친다. SearchHistoryRepositoryImpl의 정규화와 같은 규칙이라
// 이미 정규화된 값은 저장소를 지나도 바뀌지 않는다(멱등).
private val WHITESPACE_RUN = Regex("\\s+")

private fun normalizeSearchQuery(raw: String): String = raw.trim().replace(WHITESPACE_RUN, " ")
