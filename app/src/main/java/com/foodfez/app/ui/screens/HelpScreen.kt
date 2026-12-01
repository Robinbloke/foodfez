package com.foodfez.app.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.foodfez.app.R

private data class HelpSlide(val drawable: Int, val title: String, val caption: String)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HelpScreen(onBack: () -> Unit) {
    val slides = listOf(
        HelpSlide(
            R.drawable.help_slide_1,
            "Add a recipe",
            "Tap + and choose Add recipe, Add by new source, or Add to existing source."
        ),
        HelpSlide(
            R.drawable.help_slide_2,
            "Add pages from a source",
            "For a book or blog, pick Choose picture, Camera, or paste from the clipboard for each recipe page, then Finish when done."
        ),
        HelpSlide(
            R.drawable.help_slide_3,
            "Review what Food Fez found",
            "OCR fills in the name and page. Set the cooking method, add an optional food picture for the list thumbnail, then save."
        ),
        HelpSlide(
            R.drawable.help_slide_4,
            "Browse your recipes",
            "The list shows each dish with source, time, and method. Use the cog to edit, the trolley for shopping, and the heart for favourites. The cart in the top bar opens your shopping list."
        ),
        HelpSlide(
            R.drawable.help_slide_5,
            "Find recipes fast",
            "Filter by source, time, favourites, search, method, and tag groups (e.g. Meat → Beef). Tap ⊘ to clear filters."
        ),
        HelpSlide(
            R.drawable.help_slide_6,
            "Organise and back up",
            "The ⋮ menu covers Manage tags, Manage sources, Rescan, Backup, Restore, Options, Help, and About."
        )
    )
    val pagerState = rememberPagerState(pageCount = { slides.size })

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Help") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { page ->
                val slide = slides[page]
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(slide.drawable),
                        contentDescription = slide.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                    Text(slide.title, style = MaterialTheme.typography.titleLarge)
                    Text(slide.caption, style = MaterialTheme.typography.bodyLarge)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                repeat(slides.size) { index ->
                    val selected = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .padding(4.dp)
                            .size(if (selected) 10.dp else 8.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                    )
                }
            }
            Text(
                "Swipe for more tips",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
