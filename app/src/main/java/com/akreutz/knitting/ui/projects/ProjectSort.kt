package com.akreutz.knitting.ui.projects

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.akreutz.knitting.R
import com.akreutz.knitting.data.Project
import java.text.Collator

/** The orders the projects list can be sorted in, within each status section. */
enum class ProjectSort(@StringRes val label: Int) {
    Newest(R.string.sort_newest),
    Oldest(R.string.sort_oldest),
    Name(R.string.sort_name),
    ;

    fun comparator(): Comparator<Project> = when (this) {
        Newest -> byDate.reversed()
        Oldest -> byDate
        Name -> compareBy(nameCollator()) { it: Project -> it.name }.thenBy { it.id }
    }

    private companion object {
        /**
         * The date that matters for each section: when a finished project was completed, when one in progress was
         * started; projects not started yet have neither, so they fall back to the order they were added in.
         */
        val byDate: Comparator<Project> = compareBy<Project> { it.completedAt ?: it.startedAt ?: 0L }.thenBy { it.id }

        /** Compares names the way the language does, so case is ignored and umlauts sort next to their letter. */
        fun nameCollator(): Collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
    }
}

/** The top bar's sort button, with a menu of the orders and a check by the current one. */
@Composable
fun ProjectSortButton(sort: ProjectSort, onSortChange: (ProjectSort) -> Unit) {
    var menuExpanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { menuExpanded = true }) {
            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = stringResource(R.string.sort_projects))
        }
        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
            ProjectSort.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(stringResource(option.label)) },
                    leadingIcon = {
                        if (option == sort) Icon(Icons.Filled.Check, contentDescription = null)
                    },
                    onClick = {
                        menuExpanded = false
                        onSortChange(option)
                    },
                )
            }
        }
    }
}
