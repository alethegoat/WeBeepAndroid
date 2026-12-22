package it.polimi.webeep.core.ui.util

import android.content.Context
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import it.polimi.webeep.R
import it.polimi.webeep.core.common.ContentLanguage
import javax.inject.Inject

/**
 * Reads the language from a string resource because a resource always matches the language of the UI.
 * `ContextCompat.getString` also honours the per-app language below Android 13 and in the background, where the
 * application context keeps the system language.
 */
class ResourceContentLanguage @Inject constructor(@ApplicationContext private val context: Context) : ContentLanguage {
    override fun current(): String = ContextCompat.getString(context, R.string.content_language)
}
