package com.akreutz.knitting.ui.projects

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.akreutz.knitting.R
import com.akreutz.knitting.data.NewStep
import com.akreutz.knitting.data.MAX_PATTERN_SIZE
import com.akreutz.knitting.data.PaintedGrid
import com.akreutz.knitting.ui.theme.Spacing
import java.io.IOException

/**
 * A button that lets the user pick a text file holding a grid (see [parseGridLines]) and hands the parsed grid to [onImport], its colors
 * still the numbers of the file. A file that can't be read or isn't a valid grid shows a message instead.
 */
@Composable
internal fun ImportGridButton(
    onImport: (PaintedGrid) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val grid = try {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.useLines { lines ->
                // A file has at most two blocks of MAX_PATTERN_SIZE rows; the extra lines leave room for blank ones.
                parseGridLines(lines.take(MAX_PATTERN_SIZE * 8).toList())
            }
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
        if (grid != null) {
            onImport(grid)
        } else {
            Toast.makeText(context, R.string.import_grid_failed, Toast.LENGTH_LONG).show()
        }
    }
    TextButton(onClick = { launcher.launch(arrayOf("text/*")) }, modifier = modifier) {
        Icon(Icons.Filled.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(Spacing.xs))
        Text(stringResource(R.string.import_grid))
    }
}

/** A button that opens a menu of the pattern steps whose grid can be copied into the current one. */
@Composable
internal fun CopyGridButton(
    sources: List<NewStep>,
    onSelect: (NewStep) -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        TextButton(onClick = { menuOpen = true }) {
            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(Spacing.xs))
            Text(stringResource(R.string.copy_grid_from))
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            sources.forEach { source ->
                DropdownMenuItem(
                    text = {
                        Text(
                            "${source.name} · ${stringResource(R.string.pattern_size, source.patternRows ?: 0, source.patternColumns ?: 0)}",
                        )
                    },
                    onClick = {
                        menuOpen = false
                        onSelect(source)
                    },
                )
            }
        }
    }
}
