package it.polimi.webeep.core.ui.theme

import androidx.compose.ui.graphics.Color

// Text is kept at 4.5:1 and graphics at 3:1 on the surfaces where they are used; ColorContrastTest enforces it.

// ── primary ───────────────────────────────────────────────────────────
internal val PrimaryLight = Color(0xFF01499B)
internal val PrimaryDark = Color(0xFF71BFFF)
internal val PrimaryLightHighContrast = Color(0xFF00418D)
internal val PrimaryDarkHighContrast = Color(0xFFA6D6FF)
internal val OnPrimaryLight = Color(0xFFFFFFFF)
internal val OnPrimaryDark = Color(0xFF00274A)
internal val PrimaryContainerLight = Color(0xFFD6E3FF)
internal val PrimaryContainerDark = Color(0xFF014280)
internal val OnPrimaryContainerLight = Color(0xFF001B3D)
internal val OnPrimaryContainerDark = Color(0xFFD6E3FF)

// ── secondary ─────────────────────────────────────────────────────────
internal val SecondaryLight = Color(0xFF0467A8)
internal val SecondaryDark = Color(0xFFA1D5FA)
internal val SecondaryLightHighContrast = Color(0xFF014C7E)
internal val SecondaryDarkHighContrast = Color(0xFFC6E6FF)
internal val OnSecondaryLight = Color(0xFFFFFFFF)
internal val OnSecondaryDark = Color(0xFF002F49)
internal val SecondaryContainerLight = Color(0xFFCCE9FE)
internal val SecondaryContainerDark = Color(0xFF144364)
internal val OnSecondaryContainerLight = Color(0xFF002B4B)
internal val OnSecondaryContainerDark = Color(0xFFD3ECFF)

// ── tertiary ──────────────────────────────────────────────────────────
internal val TertiaryLight = Color(0xFFBF2239)
internal val TertiaryDark = Color(0xFFFD9696)
internal val TertiaryLightHighContrast = Color(0xFF950124)
internal val TertiaryDarkHighContrast = Color(0xFFFFC2C2)
internal val OnTertiaryLight = Color(0xFFFFFFFF)
internal val OnTertiaryDark = Color(0xFF5C0012)
internal val TertiaryContainerLight = Color(0xFFFFDAD6)
internal val TertiaryContainerDark = Color(0xFF7D1526)
internal val OnTertiaryContainerLight = Color(0xFF410002)
internal val OnTertiaryContainerDark = Color(0xFFFFDAD6)

// ── error ─────────────────────────────────────────────────────────────
internal val ErrorLight = Color(0xFFBA1F1C)
internal val ErrorDark = Color(0xFFFE8B83)
internal val ErrorLightHighContrast = Color(0xFF96060B)
internal val ErrorDarkHighContrast = Color(0xFFFFB9B3)
internal val OnErrorLight = Color(0xFFFFFFFF)
internal val OnErrorDark = Color(0xFF3B0000)
internal val ErrorContainerLight = Color(0xFFFFE0E0)
internal val ErrorContainerDark = Color(0xFF5C0000)
internal val OnErrorContainerLight = Color(0xFF4C0000)
internal val OnErrorContainerDark = Color(0xFFFFE0E0)

// ── background and surfaces ───────────────────────────────────────────
// The light background is a touch darker than white surfaces, so cards and grouped rows stand out; dark is true black for OLED.
internal val BackgroundLight = Color(0xFFF1F4F8)
internal val BackgroundDark = Color(0xFF000000)
internal val OnBackgroundLight = Color(0xFF11141A)
internal val OnBackgroundDark = Color(0xFFE2E8F0)
internal val SurfaceLight = Color(0xFFFFFFFF)
internal val SurfaceDark = Color(0xFF11141A)
internal val OnSurfaceLight = Color(0xFF11141A)
internal val OnSurfaceDark = Color(0xFFE2E8F0)
internal val SurfaceVariantLight = Color(0xFFEDF1F5)
internal val SurfaceVariantDark = Color(0xFF1A1D24)
internal val OnSurfaceVariantLight = Color(0xFF4A5568)
internal val OnSurfaceVariantDark = Color(0xFFA0AEC0)
internal val OnSurfaceVariantLightHighContrast = Color(0xFF384557)
internal val OnSurfaceVariantDarkHighContrast = Color(0xFFCBD5E0)
internal val SurfaceDimLight = Color(0xFFD8DEE7)
internal val SurfaceDimDark = Color(0xFF0B0D12)
internal val SurfaceBrightLight = Color(0xFFF7F9FC)
internal val SurfaceBrightDark = Color(0xFF2D323C)
internal val SurfaceContainerLowestLight = Color(0xFFFFFFFF)
internal val SurfaceContainerLowestDark = Color(0xFF050608)
internal val SurfaceContainerLowLight = Color(0xFFF1F4F9)
internal val SurfaceContainerLowDark = Color(0xFF0E1116)
internal val SurfaceContainerLight = Color(0xFFEBEFF5)
internal val SurfaceContainerDark = Color(0xFF151920)
internal val SurfaceContainerHighLight = Color(0xFFE5EAF1)
internal val SurfaceContainerHighDark = Color(0xFF1C2029)
internal val SurfaceContainerHighestLight = Color(0xFFDFE5ED)
internal val SurfaceContainerHighestDark = Color(0xFF262B35)

// ── outlines and scrim ────────────────────────────────────────────────
internal val OutlineLight = Color(0xFF707E92)
internal val OutlineDark = Color(0xFF718096)
internal val OutlineLightHighContrast = Color(0xFF586679)
internal val OutlineDarkHighContrast = Color(0xFFA0AEC0)
internal val OutlineVariantLight = Color(0xFFCBD5E0)
internal val OutlineVariantDark = Color(0xFF4A5568)
internal val OutlineVariantLightHighContrast = Color(0xFF758192)
internal val OutlineVariantDarkHighContrast = Color(0xFF7F8EA3)
internal val ScrimLight = Color(0xFF000000)
internal val ScrimDark = Color(0xFF000000)

// ── inverse ───────────────────────────────────────────────────────────
internal val InverseSurfaceLight = Color(0xFF1A202C)
internal val InverseSurfaceDark = Color(0xFFEDF2F7)
internal val InverseOnSurfaceLight = Color(0xFFEDF2F7)
internal val InverseOnSurfaceDark = Color(0xFF1A202C)
internal val InversePrimaryLight = Color(0xFFA5C8FF)

// ── success ───────────────────────────────────────────────────────────
internal val SuccessLight = Color(0xFF18702D)
internal val SuccessDark = Color(0xFF7BD88A)
internal val SuccessLightHighContrast = Color(0xFF00551A)
internal val OnSuccessLight = Color(0xFFFFFFFF)
internal val OnSuccessDark = Color(0xFF00390F)
internal val SuccessContainerLight = Color(0xFFC8E6C9)
internal val SuccessContainerDark = Color(0xFF0F4D1C)
internal val OnSuccessContainerLight = Color(0xFF0B3D0F)
internal val OnSuccessContainerDark = Color(0xFFB9F0C0)

// ── warning ───────────────────────────────────────────────────────────
internal val WarningLight = Color(0xFF965501)
internal val WarningDark = Color(0xFFFFB74D)
internal val WarningLightHighContrast = Color(0xFF6E3C01)
internal val OnWarningLight = Color(0xFFFFFFFF)
internal val OnWarningDark = Color(0xFF3F2400)

// ── file types ────────────────────────────────────────────────────────
internal val FilePdfLight = Color(0xFFDB4241)
internal val FilePdfDark = Color(0xFFFEA199)
internal val FilePdfLightHighContrast = Color(0xFFC0242B)
internal val FileWordLight = Color(0xFF3B7BD3)
internal val FileWordDark = Color(0xFF94C0FE)
internal val FileWordLightHighContrast = Color(0xFF2263B8)
internal val FileExcelLight = Color(0xFF2B8B43)
internal val FileExcelDark = Color(0xFF8ED197)
internal val FileExcelLightHighContrast = Color(0xFF05752D)
internal val FilePowerPointLight = Color(0xFFC35E14)
internal val FilePowerPointDark = Color(0xFFF8A87B)
internal val FilePowerPointLightHighContrast = Color(0xFFA34A00)
internal val FileZipLight = Color(0xFFAB56CE)
internal val FileZipDark = Color(0xFFE0A0FC)
internal val FileZipLightHighContrast = Color(0xFF933EB5)
internal val FileFolderLight = Color(0xFFA17204)
internal val FileFolderDark = Color(0xFFDFB773)
internal val FileFolderLightHighContrast = Color(0xFF855E05)
internal val FileLinkLight = Color(0xFF0983B5)
internal val FileLinkDark = Color(0xFF82C7F0)
internal val FileLinkLightHighContrast = Color(0xFF006C97)
internal val FileMediaLight = Color(0xFF028984)
internal val FileMediaDark = Color(0xFF67D2CC)
internal val FileMediaLightHighContrast = Color(0xFF056965)
internal val FileCodeLight = Color(0xFFB25E98)
internal val FileCodeDark = Color(0xFFEAA4D2)
internal val FileCodeLightHighContrast = Color(0xFF92417A)
internal val FileGenericLight = Color(0xFF747C88)
internal val FileGenericDark = Color(0xFFB8BEC8)
internal val FileGenericLightHighContrast = Color(0xFF5E6570)

// ── favourite ─────────────────────────────────────────────────────────
internal val FavouriteLight = Color(0xFF9C7507)
internal val FavouriteDark = Color(0xFFFFD54A)
internal val FavouriteLightHighContrast = Color(0xFF7F5F04)

// ── media overlays and glass ──────────────────────────────────────────
internal val MediaScrim = Color(0xFF000000)
internal val OnMedia = Color(0xFFFFFFFF)
internal val GlassHighlight = Color(0xFFFFFFFF)

/** Opacity of [MediaScrim] behind the viewer's floating controls: [OnMedia] stays readable over a white page. */
internal const val MEDIA_BAR_SCRIM_ALPHA = 0.75f

// ── aurora glows ──────────────────────────────────────────────────────
internal val AuroraPrimaryLight = Color(0xFF8BB6FF)
internal val AuroraPrimaryDark = Color(0xFF1B6FD6)
internal val AuroraSecondaryLight = Color(0xFF6EC8FF)
internal val AuroraSecondaryDark = Color(0xFF2A8FE8)
internal val AuroraTertiaryLight = Color(0xFFFFC1D6)
internal val AuroraTertiaryDark = Color(0xFF3E6FD8)
