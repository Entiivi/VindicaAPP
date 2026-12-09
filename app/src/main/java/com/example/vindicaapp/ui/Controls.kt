package com.example.vindicaapp.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.vindicaapp.domain.Entry
import com.example.vindicaapp.domain.Status
import com.example.vindicaapp.domain.categories
import com.example.vindicaapp.domain.money
import com.example.vindicaapp.ui.theme.amountMedium

@Composable
fun Screen(state: LazyListState = rememberLazyListState(), content: LazyListScope.() -> Unit) {
    LazyColumn(state = state, contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(13.8.dp), content = content)
}

@Composable
fun Heading(title: String) =
    Text(title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)

@Composable
fun LoadingNotice(message: String) {
    Column(
        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Note(message)
        LinearProgressIndicator(Modifier.fillMaxWidth())
    }
}

@Composable
fun Note(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

private val panelShape = RoundedCornerShape(22.dp)
private val actionShape = RoundedCornerShape(24.dp)

@Composable
fun Panel(
    modifier: Modifier = Modifier,
    padding: Dp = 18.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val interaction = if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick)
    Column(
        modifier.fillMaxWidth().clip(panelShape)
            .background(MaterialTheme.colorScheme.surfaceContainer).then(interaction).padding(padding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}

@Composable
fun PrimaryAction(title: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick, Modifier.fillMaxWidth(), enabled, shape = actionShape) { Text(title) }
}

@Composable
fun Action(title: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick, modifier = Modifier.fillMaxWidth(), enabled = enabled,
        shape = actionShape,
        border = BorderStroke(
            1.dp, MaterialTheme.colorScheme.outline.copy(alpha = if (enabled) 0.65f else 0.25f)
        ),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
        )
    ) { Text(title) }
}

internal fun Modifier.cardFog(color: Color, radius: Dp): Modifier = drawBehind {
    for (layer in 4 downTo 1) {
        val spread = layer.dp.toPx()
        drawRoundRect(
            color = color.copy(alpha = 0.035f),
            topLeft = Offset(-spread, -spread),
            size = Size(size.width + 2 * spread, size.height + 2 * spread),
            cornerRadius = CornerRadius(radius.toPx() + spread)
        )
    }
}

@Composable
fun <T> Choice(title: String, value: T, options: List<T>, enabled: Boolean = true,
               label: (T) -> String, onChange: (T) -> Unit) {
    var show by remember { mutableStateOf(false) }
    Box {
        Action("${title}: ${label(value)}", enabled) { show = true }
        DropdownMenu(show, onDismissRequest = { show = false }) {
            options.forEach {
                DropdownMenuItem(text = { Text(label(it)) }, onClick = { show = false; onChange(it) })
            }
        }
    }
}

@Composable
fun StatusMark(status: Status) {
    val color = when (status) {
        Status.ERROR -> Color(0xFFE36A6E)
        Status.PROCESSING -> Color(0xFFF6CF61)
        Status.READY -> Color(0xFF61A776)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(9.2.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(20.dp).background(
                Brush.radialGradient(listOf(color.copy(alpha = 0.30f), Color.Transparent)),
                CircleShape
            ),
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.size(12.dp).background(color, CircleShape))
        }
        Note(status.title)
    }
}

@Composable
fun Line(title: String, subtitle: String? = null, trailing: String? = null, onClick: (() -> Unit)? = null) {
    Panel(padding = 14.dp, onClick = onClick) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(13.8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.45.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                subtitle?.let { Note(it) }
            }
            trailing?.let { Text(it, style = MaterialTheme.typography.amountMedium) }
        }
    }
}

@Composable
fun TransactionLine(entry: Entry, edit: (() -> Unit)? = null) {
    val amount = money(entry.amount, entry.currency)
    Line(entry.description, "${entry.day} · ${categories[entry.category].orEmpty()}",
        if (entry.amount > 0) "+${amount}" else amount, edit)
}
