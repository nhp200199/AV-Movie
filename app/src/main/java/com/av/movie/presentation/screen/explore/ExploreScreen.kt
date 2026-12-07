package com.av.movie.presentation.screen.explore

import android.util.Log
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.av.avmovie.R
import com.av.movie.core.utils.getFullBackdropPath
import com.av.movie.core.utils.getFullPosterPath
import com.av.movie.dataTest.MODEL_POPULAR_MOVIES
import com.av.movie.domain.model.Movie
import com.av.movie.presentation.components.MovieItem
import com.av.movie.presentation.components.PrefetchLazyGridImages
import com.av.movie.presentation.components.PrefetchLazyListImages

@Composable
fun ExploreScreenVM(
    vm: ExploreViewModel,
    onNavigateExploreFilterScreen: () -> Unit,
    onNavigateToMovieDetail: (Movie) -> Unit,
    onNavigateToSearchScreen: () -> Unit = {}
) {
    val searchUiState by vm.filteredSearchUiState.collectAsStateWithLifecycle()

    ExploreScreen(
        searchUiState = searchUiState,
        onMovieSearch = { vm.onSearchMovie(it) },
        onNavigateExploreFilterScreen = onNavigateExploreFilterScreen,
        onNavigateToMovieDetail = onNavigateToMovieDetail,
        onNavigateToSearchScreen = onNavigateToSearchScreen
    )
}

@Composable
fun ExploreScreen(
    searchUiState: SearchUiState,
    onMovieSearch: (query: String) -> Unit,
    onNavigateExploreFilterScreen: () -> Unit,
    onNavigateToMovieDetail: (Movie) -> Unit,
    modifier: Modifier = Modifier,
    onNavigateToSearchScreen: () -> Unit = {}
) {
    LaunchedEffect(searchUiState) {
        Log.d("PhucNguyen", "ExploreScreen: $searchUiState")
    }

    Box(
        modifier = modifier
            .fillMaxSize()
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
        ) {
            ExploreToolBar(
                onSearchClick = onNavigateToSearchScreen,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(32.dp))

//        SearchHistory(
//            histories = MODEL_POPULAR_MOVIES,
//            modifier = Modifier
//                .padding(horizontal = 8.dp)
//        )

        SearchResult(
            movies = (searchUiState as? SearchUiState.Success)?.movies ?: MODEL_POPULAR_MOVIES,
            TVs = MODEL_POPULAR_MOVIES,
            modifier = Modifier
                .padding(horizontal = 8.dp),
            onNavigateToMovieDetail = onNavigateToMovieDetail
        )

//        if (true) {
//            SearchHistory()
//        } else {
//            SearchResults()
//        }
        }

        //TODO: Display this button only when the search is available
        ElevatedButton(
            onClick = onNavigateExploreFilterScreen,
            modifier = Modifier
                .align(Alignment.BottomCenter),
            colors = ButtonDefaults.elevatedButtonColors(
                contentColor = Color.Black
            )
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.List,
                contentDescription = stringResource(R.string.explore_filter_button)
            )
            Text(text = stringResource(R.string.explore_filter_button))
        }
    }
}

@Composable
fun SearchResult(
    movies: List<Movie>,
    TVs: List<Movie>,
    onNavigateToMovieDetail: (Movie) -> Unit,
    modifier: Modifier = Modifier
) {
    val moviesTitle = stringResource(R.string.explore_section_movies)
    val tvShowsTitle = stringResource(R.string.explore_section_tv_shows)

    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(32.dp)
    ) {
        item(key = "movies", contentType = "movie_row") {
            SectionWithItems(
                sectionName = moviesTitle,
                count = movies.size,
                key = { movies[it].id },
                imageUrlAt = { getFullPosterPath(movies[it].posterPath) }
            ) {
                MovieItem(
                    movie = movies[it],
                    modifier = Modifier.width(110.dp),
                    onNavigateToMovieDetail = onNavigateToMovieDetail
                )
            }
        }

        item(key = "tv_shows", contentType = "movie_row") {
            SectionWithItems(
                sectionName = tvShowsTitle,
                count = TVs.size,
                key = { TVs[it].id },
                imageUrlAt = { getFullBackdropPath(TVs[it].backdropPath) }
            ) {
                MovieItem(
                    movie = TVs[it],
                    modifier = Modifier.width(250.dp),
                    isBackdrop = true,
                    onNavigateToMovieDetail = onNavigateToMovieDetail
                )
            }
        }
    }
}

@Composable
fun SectionWithItems(
    sectionName: String,
    count: Int,
    key: (Int) -> Any,
    modifier: Modifier = Modifier,
    imageUrlAt: ((Int) -> String)? = null,
    content:  @Composable (LazyItemScope.(index: Int) -> Unit)
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(fontSize = 16.sp, color = Color.White, text = sectionName, fontWeight = FontWeight.SemiBold)
        }

        Spacer(modifier = Modifier.height(16.dp))

        val listState = rememberLazyListState()
        if (imageUrlAt != null) {
            PrefetchLazyListImages(
                listState = listState,
                itemCount = count,
                imageUrlAt = imageUrlAt
            )
        }

        LazyRow(
            state = listState,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(
                count = count,
                key = key,
                contentType = { "movie" }
            ) {
                content(this, it)
            }
        }
    }
}

@Composable
fun SearchHistory(
    histories: List<Movie>,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
    ) {
        Text(
            text = stringResource(R.string.explore_recent_history),
            style = TextStyle(
                color = Color.White,
                fontSize = 16.sp,
            )
        )

        Spacer(modifier = Modifier.height(12.dp))

        val gridState = rememberLazyGridState()
        PrefetchLazyGridImages(
            gridState = gridState,
            itemCount = histories.size,
            imageUrlAt = { getFullPosterPath(histories[it].posterPath) }
        )

        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(3),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),

        ) {
            items(
                count = histories.size,
                key = { histories[it].id },
                contentType = { "movie_poster" }
            ) {
                MovieItem(movie = histories[it])
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreToolBar(
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(28.dp)
    val searchBarColors = SearchBarDefaults.colors()
    val inputFieldColors = SearchBarDefaults.inputFieldColors()

    Row(
        modifier = modifier
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = shape,
            color = searchBarColors.containerColor,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(shape)
                .clickable(onClick = onSearchClick)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = stringResource(R.string.explore_search_cd),
                    tint = inputFieldColors.focusedLeadingIconColor
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.explore_search_placeholder),
                    color = inputFieldColors.focusedPlaceholderColor
                )
            }
        }
    }
}

@Preview
@Composable
fun SearchHistoryPreview() {
    SearchHistory(
        histories = MODEL_POPULAR_MOVIES,
        modifier = Modifier
            .padding(PaddingValues(horizontal = 8.dp))
    )
}
@Preview
@Composable
fun ExploreToolBarPreview() {
    ExploreToolBar(
        onSearchClick = {}
    )
}

@Preview
@Composable
fun ExploreScreenPreview() {
    ExploreScreen(
        searchUiState = SearchUiState.Initial,
        onMovieSearch = {},
        onNavigateExploreFilterScreen = {},
        onNavigateToMovieDetail = {}
    )
}


@OptIn(ExperimentalMaterial3Api::class)
@Preview
@Composable
fun SearchBarSample() {
    val textFieldState = rememberTextFieldState()
    var expanded by rememberSaveable { mutableStateOf(false) }

    Box(
        Modifier
            .fillMaxSize()
            .semantics { isTraversalGroup = true }) {
        SearchBar(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .semantics { traversalIndex = 0f },
            inputField = {
                SearchBarDefaults.InputField(
                    onQueryChange = { },
                    query = textFieldState.text.toString(),
                    onSearch = { expanded = false },
                    expanded = expanded,
                    onExpandedChange = { expanded = it },
                    placeholder = { Text("Hinted search text") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = { Icon(Icons.Default.MoreVert, contentDescription = null) },
                )
            },
            expanded = expanded,
            onExpandedChange = { expanded = it },
        ) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                repeat(4) { idx ->
                    val resultText = "Suggestion $idx"
                    ListItem(
                        headlineContent = { Text(resultText) },
                        supportingContent = { Text("Additional info") },
                        leadingContent = { Icon(Icons.Filled.Star, contentDescription = null) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier =
                        Modifier
                            .clickable {
                                textFieldState.setTextAndPlaceCursorAtEnd(resultText)
                                expanded = false
                            }
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, top = 72.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.semantics { traversalIndex = 1f },
        ) {
            val list = List(100) { "Text $it" }
            items(count = list.size) {
                Text(
                    text = list[it],
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                )
            }
        }
    }
}