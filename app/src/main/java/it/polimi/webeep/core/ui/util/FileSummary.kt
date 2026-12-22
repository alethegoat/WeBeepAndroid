package it.polimi.webeep.core.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import it.polimi.webeep.R
import it.polimi.webeep.core.common.FileUtils

/** How much space a set of downloads takes, e.g. `12 file · 320.0 MB`. */
@Composable
fun fileCountAndSize(fileCount: Int, sizeBytes: Long): String =
    pluralStringResource(R.plurals.storage_file_count, fileCount, fileCount) + " · " + FileUtils.formatFileSize(sizeBytes)
