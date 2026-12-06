package com.example.vindicaapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.vindicaapp.domain.Entry
import com.example.vindicaapp.domain.Status
import com.example.vindicaapp.domain.categories
import com.example.vindicaapp.domain.money

@Composable
fun Screen(content: LazyListScope.() -> Unit) {
    LazyColumn(contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

@Composable
fun Heading(title: String) = Text(title, style = MaterialTheme.typography.titleLarge)

@Composable
fun Note(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
fun Action(title: String, enabled: Boolean = true, onClick: () -> Unit) {
    OutlinedButton(onClick, Modifier.fillMaxWidth(), enabled, shape = RectangleShape) { Text(title) }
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
        Status.ERROR -> Color(0xFFD64046)
        Status.PROCESSING -> Color(0xFFF2BE32)
        Status.READY -> Color(0xFF378751)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).background(color, CircleShape)
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
        Note(status.title)
    }
}

@Composable
fun Line(title: String, subtitle: String? = null, trailing: String? = null, onClick: (() -> Unit)? = null) {
    val clickable = if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick)
    Column(Modifier.fillMaxWidth().then(clickable)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                subtitle?.let { Note(it) }
            }
            trailing?.let { Text(it) }
        }
        HorizontalDivider()
    }
}

@Composable
fun TransactionLine(entry: Entry, edit: (() -> Unit)? = null) {
    val amount = money(entry.amount, entry.currency)
    Line(entry.description, "${entry.day} · ${categories[entry.category].orEmpty()}",
        if (entry.amount > 0) "+${amount}" else amount, edit)
}
