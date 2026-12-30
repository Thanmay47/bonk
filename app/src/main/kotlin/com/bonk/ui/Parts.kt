package com.bonk.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bonk.bonk

/** A screen with a large collapsing title. */
@Composable
fun BonkScreen(
    title: String,
    navigation: @Composable () -> Unit = {},
    actions: @Composable () -> Unit = {},
    floating: @Composable () -> Unit = {},
    list: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit,
) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(title) },
                navigationIcon = navigation,
                actions = { actions() },
                scrollBehavior = scroll,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.bar,
                ),
            )
        },
        floatingActionButton = floating,
        // The navigation bar below already covers the bottom inset.
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 640.dp).fillMaxSize(),
                state = list,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 76.dp),
                content = content,
            )
        }
    }
}

private val BLOCK_GAP = 20.dp
private val ROW_GAP = 3.dp

/** One piece of a [BonkScreen]. */
fun LazyListScope.block(key: Any? = null, content: @Composable () -> Unit) {
    item(key) { Box(Modifier.padding(bottom = BLOCK_GAP)) { content() } }
}

/** Like a [Section] of rows, but only builds the rows on screen. For lists that can get long. */
fun LazyListScope.rows(title: String, detail: String? = null, count: Int, row: @Composable (Int) -> Unit) {
    item(contentType = "heading") { SectionHeading(title, detail) }
    items(count, contentType = { "row" }) { index ->
        Box(Modifier.padding(bottom = if (index == count - 1) BLOCK_GAP else ROW_GAP)) { row(index) }
    }
}

@Composable
private fun SectionHeading(title: String, detail: String?) {
    Column(Modifier.padding(start = 4.dp, bottom = 11.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.semantics { heading() })
        if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun Section(title: String, detail: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column {
        SectionHeading(title, detail)
        Column(verticalArrangement = Arrangement.spacedBy(ROW_GAP), content = content)
    }
}

/** Rows in a group sit close together, with round corners on the outside of the group only. */
fun groupShape(index: Int, count: Int): Shape {
    val outer = 24.dp
    val inner = 6.dp
    val top: Dp = if (index == 0) outer else inner
    val bottom: Dp = if (index == count - 1) outer else inner
    return RoundedCornerShape(top, top, bottom, bottom)
}

@Composable
fun GroupRow(
    index: Int,
    count: Int,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    title: String,
    detail: String? = null,
    /** Makes the whole row one switch or checkbox, so it is easy to hit and screen readers say what it changes. */
    checked: Boolean? = null,
    onChecked: (Boolean) -> Unit = {},
) {
    val body: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            leading?.invoke()
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            trailing?.invoke()
        }
    }
    val color = MaterialTheme.colorScheme.surfaceContainer
    if (checked != null) Surface(checked, onChecked, enabled = enabled, shape = groupShape(index, count), color = color, content = body)
    else if (onClick != null) Surface(onClick = onClick, enabled = enabled, shape = groupShape(index, count), color = color, content = body)
    else Surface(shape = groupShape(index, count), color = color, content = body)
}

@Composable
fun Panel(
    modifier: Modifier = Modifier,
    index: Int = 0,
    count: Int = 1,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(modifier.fillMaxWidth(), shape = groupShape(index, count), color = color) {
        Column(Modifier.padding(20.dp), content = content)
    }
}

@Composable
fun Glyph(@DrawableRes id: Int, description: String?, modifier: Modifier = Modifier) =
    Icon(painterResource(id), description, modifier)

@Composable
fun AppIcon(app: String, size: Dp = 36.dp) {
    val apps = LocalContext.current.bonk.apps
    val icon by produceState(apps.loadedIcon(app), app) { value = apps.icon(app) }
    val bitmap = icon?.bitmap
    if (bitmap != null) {
        Image(bitmap, null, Modifier.size(size))
    } else if (icon == null) {
        Spacer(Modifier.size(size))
    } else {
        Box(Modifier.size(size).background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.medium), contentAlignment = Alignment.Center) {
            Text(apps.label(app).take(1), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}
