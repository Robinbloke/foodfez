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
            "Tap + and pick a picture from Photos, Files, Camera, or paste from the clipboard."
        ),
        HelpSlide(
            R.drawable.help_slide_2,
            "Review what Food Fez found",
            "OCR suggests a name, page number, and tags. Add an optional food picture for the list thumbnail, then save."
        ),
        HelpSlide(
            R.drawable.help_slide_3,
            "Add by new source",
            "Scan a book cover or blog title, confirm the source name, then add recipe pages (and food pics) in a loop — all tagged with that source."
        ),
        HelpSlide(
            R.drawable.help_slide_4,
            "Find recipes fast",
            "Filter by source, method, maximum time, favourites, and tag groups (e.g. Meat → Chicken). Tap ⊘ to clear filters. Open a recipe to pinch-zoom the page, or switch to details for the text and edit cog."
        ),
        HelpSlide(
            R.drawable.help_slide_5,
            "Organise and back up",
            "Manage sources and tag groups from the menu. Options control how titles display. Backup and Restore save everything under Documents/FoodFez."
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
