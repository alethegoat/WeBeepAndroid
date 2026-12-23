package it.polimi.webeep.core.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Extended colors not covered by Material 3 roles. Always provided by
 * [WeBeepTheme], also when dynamic color is on.
 */
@Immutable
data class WeBeepColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val filePdf: Color,
    val fileWord: Color,
    val fileExcel: Color,
    val filePowerPoint: Color,
    val fileZip: Color,
    val fileFolder: Color,
    val fileLink: Color,
    val fileGeneric: Color,
    /** Images, video and audio. */
    val fileMedia: Color,
    val fileCode: Color,
    /** Course cover colours, one per [CourseArtFamily] in declaration order. */
    val courseCovers: List<CourseCoverColors>,
    /** Base color for overlays on images/video; apply alpha at the call site. */
    val mediaScrim: Color,
    val onMedia: Color,
    /** Star marking a favourite on app surfaces. */
    val favourite: Color,
    /** Same star on top of a photo, behind a scrim. */
    val favouriteOnMedia: Color,
    /** Base color for glass borders/highlights; apply alpha at the call site. */
    val glassHighlight: Color,
    val auroraPrimary: Color,
    val auroraSecondary: Color,
    val auroraTertiary: Color
)

internal val LightWeBeepColors = WeBeepColors(
    success = SuccessLight,
    onSuccess = OnSuccessLight,
    successContainer = SuccessContainerLight,
    onSuccessContainer = OnSuccessContainerLight,
    warning = WarningLight,
    onWarning = OnWarningLight,
    filePdf = FilePdfLight,
    fileWord = FileWordLight,
    fileExcel = FileExcelLight,
    filePowerPoint = FilePowerPointLight,
    fileZip = FileZipLight,
    fileFolder = FileFolderLight,
    fileLink = FileLinkLight,
    fileGeneric = FileGenericLight,
    fileMedia = FileMediaLight,
    fileCode = FileCodeLight,
    courseCovers = CourseCoversLight,
    mediaScrim = MediaScrim,
    onMedia = OnMedia,
    favourite = FavouriteLight,
    favouriteOnMedia = FavouriteOnMedia,
    glassHighlight = GlassHighlight,
    auroraPrimary = AuroraPrimaryLight,
    auroraSecondary = AuroraSecondaryLight,
    auroraTertiary = AuroraTertiaryLight
)

internal val DarkWeBeepColors = WeBeepColors(
    success = SuccessDark,
    onSuccess = OnSuccessDark,
    successContainer = SuccessContainerDark,
    onSuccessContainer = OnSuccessContainerDark,
    warning = WarningDark,
    onWarning = OnWarningDark,
    filePdf = FilePdfDark,
    fileWord = FileWordDark,
    fileExcel = FileExcelDark,
    filePowerPoint = FilePowerPointDark,
    fileZip = FileZipDark,
    fileFolder = FileFolderDark,
    fileLink = FileLinkDark,
    fileGeneric = FileGenericDark,
    fileMedia = FileMediaDark,
    fileCode = FileCodeDark,
    courseCovers = CourseCoversDark,
    mediaScrim = MediaScrim,
    onMedia = OnMedia,
    favourite = FavouriteDark,
    favouriteOnMedia = FavouriteOnMedia,
    glassHighlight = GlassHighlight,
    auroraPrimary = AuroraPrimaryDark,
    auroraSecondary = AuroraSecondaryDark,
    auroraTertiary = AuroraTertiaryDark
)

internal val LightHighContrastWeBeepColors = LightWeBeepColors.copy(
    success = SuccessLightHighContrast,
    warning = WarningLightHighContrast,
    filePdf = FilePdfLightHighContrast,
    fileWord = FileWordLightHighContrast,
    fileExcel = FileExcelLightHighContrast,
    filePowerPoint = FilePowerPointLightHighContrast,
    fileZip = FileZipLightHighContrast,
    fileFolder = FileFolderLightHighContrast,
    fileLink = FileLinkLightHighContrast,
    fileGeneric = FileGenericLightHighContrast,
    fileMedia = FileMediaLightHighContrast,
    fileCode = FileCodeLightHighContrast,
    favourite = FavouriteLightHighContrast
)

/** The dark colors already meet the high-contrast targets, so only the light theme has its own set. */
internal fun weBeepColors(darkTheme: Boolean, highContrast: Boolean): WeBeepColors = when {
    darkTheme -> DarkWeBeepColors
    highContrast -> LightHighContrastWeBeepColors
    else -> LightWeBeepColors
}

internal val LocalWeBeepColors = staticCompositionLocalOf { LightWeBeepColors }
