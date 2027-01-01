package com.example.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Ícones do Material Design que não estão no pacote básico. O pacote completo traz milhares deles
 * e deixaria o app vários megabytes maior.
 */
object AppIcons {
    val ListAlt: ImageVector by lazy {
        icon(
            "ListAlt",
            "M11 7h6v2h-6zM11 11h6v2h-6zM11 15h6v2h-6zM7 7h2v2L7 9zM7 11h2v2L7 13zM7 15h2v2L7 17zM20.1 3L3.9 3c-0" +
            ".5 0 -0.9 0.4 -0.9 0.9v16.2c0 0.4 0.4 0.9 0.9 0.9h16.2c0.4 0 0.9 -0.5 0.9 -0.9L21 3.9c0 -0.5 -0.5 -0" +
            ".9 -0.9 -0.9zM19 19L5 19L5 5h14v14z",
            autoMirror = true
        )
    }

    val ListAltFilled: ImageVector by lazy {
        icon(
            "ListAltFilled",
            "M19 5v14L5 19L5 5h14m1.1 -2L3.9 3c-0.5 0 -0.9 0.4 -0.9 0.9v16.2c0 0.4 0.4 0.9 0.9 0.9h16.2c0.4 0 0.9" +
            " -0.5 0.9 -0.9L21 3.9c0 -0.5 -0.5 -0.9 -0.9 -0.9zM11 7h6v2h-6L11 7zM11 11h6v2h-6v-2zM11 15h6v2h-6zM7" +
            " 7h2v2L7 9zM7 11h2v2L7 13zM7 15h2v2L7 17z",
            autoMirror = true
        )
    }

    val DragHandle: ImageVector by lazy {
        icon("DragHandle", "M20 9H4v2h16V9zM4 15h16v-2H4v2z")
    }

    val Group: ImageVector by lazy {
        icon(
            "Group",
            "M16 11c1.66 0 2.99 -1.34 2.99 -3S17.66 5 16 5c-1.66 0 -3 1.34 -3 3s1.34 3 3 3zM8 11c1.66 0 2.99 -1.34 2.99 -3" +
            "S9.66 5 8 5C6.34 5 5 6.34 5 8s1.34 3 3 3zM8 13c-2.33 0 -7 1.17 -7 3.5V19h14v-2.5c0 -2.33 -4.67 -3.5 -7 -3.5zM16" +
            " 13c-0.29 0 -0.62 0.02 -0.97 0.05c1.16 0.84 1.97 1.97 1.97 3.45V19h6v-2.5c0 -2.33 -4.67 -3.5 -7 -3.5z"
        )
    }

    val ContentPaste: ImageVector by lazy {
        icon(
            "ContentPaste",
            "M19 2h-4.18C14.4 0.84 13.3 0 12 0c-1.3 0 -2.4 0.84 -2.82 2L5 2c-1.1 0 -2 0.9 -2 2v16c0 1.1 0.9 2 2 2" +
            "h14c1.1 0 2 -0.9 2 -2L21 4c0 -1.1 -0.9 -2 -2 -2zM12 2c0.55 0 1 0.45 1 1s-0.45 1 -1 1s-1 -0.45 -1 -1s" +
            "0.45 -1 1 -1zM19 20L5 20L5 4h2v3h10L17 4h2v16z"
        )
    }

    val Swap: ImageVector by lazy {
        icon("Swap", "M6.99 11L3 15l3.99 4v-3H14v-2H6.99v-3zM21 9l-3.99 -4v3H10v2h7.01v3L21 9z")
    }

    val ContentCopy: ImageVector by lazy {
        icon(
            "ContentCopy",
            "M16 1L4 1c-1.1 0 -2 0.9 -2 2v14h2L4 3h12L16 1zM19 5L8 5c-1.1 0 -2 0.9 -2 2v14c0 1.1 0.9 2 2 2h11c1.1" +
            " 0 2 -0.9 2 -2L21 7c0 -1.1 -0.9 -2 -2 -2zM19 21L8 21L8 7h11v14z"
        )
    }

    val EventAvailable: ImageVector by lazy {
        icon(
            "EventAvailable",
            "M19 3h-1L18 1h-2v2L8 3L8 1L6 1v2L5 3c-1.1 0 -2 0.9 -2 2v14c0 1.1 0.9 2 2 2h14c1.1 0 2 -0.9 2 -2L21 5" +
            "c0 -1.1 -0.9 -2 -2 -2zM19 19L5 19L5 9h14v10zM5 7L5 5h14v2L5 7zM10.56 17.46l5.93 -5.93l-1.06 -1.06l-4" +
            ".87 4.87l-2.11 -2.11l-1.06 1.06z"
        )
    }

    val EventAvailableFilled: ImageVector by lazy {
        icon(
            "EventAvailableFilled",
            "M16.53 11.06L15.47 10l-4.88 4.88l-2.12 -2.12l-1.06 1.06L10.59 17l5.94 -5.94zM19 3h-1L18 1h-2v2L8 3L8" +
            " 1L6 1v2L5 3c-1.11 0 -1.99 0.9 -1.99 2L3 19c0 1.1 0.89 2 2 2h14c1.1 0 2 -0.9 2 -2L21 5c0 -1.1 -0.9 -" +
            "2 -2 -2zM19 19L5 19L5 8h14v11z"
        )
    }

    val FitnessCenter: ImageVector by lazy {
        icon(
            "FitnessCenter",
            "M20.57 14.86L22 13.43L20.57 12L17 15.57L8.43 7L12 3.43L10.57 2L9.14 3.43L7.71 2L5.57 4.14L4.14 2.71L" +
            "2.71 4.14l1.43 1.43L2 7.71l1.43 1.43L2 10.57L3.43 12L7 8.43L15.57 17L12 20.57L13.43 22l1.43 -1.43L16" +
            ".29 22l2.14 -2.14l1.43 1.43l1.43 -1.43l-1.43 -1.43L22 16.29l-1.43 -1.43z"
        )
    }

    val FitnessCenterFilled: ImageVector by lazy {
        icon(
            "FitnessCenterFilled",
            "M20.57 14.86L22 13.43L20.57 12L17 15.57L8.43 7L12 3.43L10.57 2L9.14 3.43L7.71 2L5.57 4.14L4.14 2.71L" +
            "2.71 4.14l1.43 1.43L2 7.71l1.43 1.43L2 10.57L3.43 12L7 8.43L15.57 17L12 20.57L13.43 22l1.43 -1.43L16" +
            ".29 22l2.14 -2.14l1.43 1.43l1.43 -1.43l-1.43 -1.43L22 16.29z"
        )
    }

    val QrCode2: ImageVector by lazy {
        icon(
            "QrCode2",
            "M15 21h-2v-2h2V21zM13 14h-2v5h2V14zM21 12h-2v4h2V12zM19 10h-2v2h2V10zM7 12H5v2h2V12zM5 10H3v2h2V10zM" +
            "12 5h2V3h-2V5zM4.5 4.5v3h3v-3H4.5zM9 9H3V3h6V9zM4.5 16.5v3h3v-3H4.5zM9 21H3v-6h6V21zM16.5 4.5v3h3v-3" +
            "H16.5zM21 9h-6V3h6V9zM19 19v-3l-4 0v2h2v3h4v-2H19zM17 12l-4 0v2h4V12zM13 10H7v2h2v2h2v-2h2V10zM14 9V" +
            "7h-2V5h-2v4L14 9zM6.75 5.25h-1.5v1.5h1.5V5.25zM6.75 17.25h-1.5v1.5h1.5V17.25zM18.75 5.25h-1.5v1.5h1." +
            "5V5.25z"
        )
    }

    val UploadFile: ImageVector by lazy {
        icon(
            "UploadFile",
            "M14 2H6C4.9 2 4.01 2.9 4.01 4L4 20c0 1.1 0.89 2 1.99 2H18c1.1 0 2 -0.9 2 -2V8L14 2zM18 20H6V4h7v5h5V" +
            "20zM8 15.01l1.41 1.41L11 14.84V19h2v-4.16l1.59 1.59L16 15.01L12.01 11L8 15.01z"
        )
    }

    val Visibility: ImageVector by lazy {
        icon(
            "Visibility",
            "M12 6c3.79 0 7.17 2.13 8.82 5.5C19.17 14.87 15.79 17 12 17s-7.17 -2.13 -8.82 -5.5C4.83 8.13 8.21 6 1" +
            "2 6m0 -2C7 4 2.73 7.11 1 11.5C2.73 15.89 7 19 12 19s9.27 -3.11 11 -7.5C21.27 7.11 17 4 12 4zM12 9c1." +
            "38 0 2.5 1.12 2.5 2.5S13.38 14 12 14s-2.5 -1.12 -2.5 -2.5S10.62 9 12 9m0 -2c-2.48 0 -4.5 2.02 -4.5 4" +
            ".5S9.52 16 12 16s4.5 -2.02 4.5 -4.5S14.48 7 12 7z"
        )
    }

    val ShowChart: ImageVector by lazy {
        icon("ShowChart", "M3.5 18.49l6 -6.01l4 4L22 6.92l-1.41 -1.41l-7.09 7.97l-4 -4L2 16.99z", autoMirror = true)
    }

    private fun icon(name: String, path: String, autoMirror: Boolean = false): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, viewportWidth = 24f, viewportHeight = 24f, autoMirror = autoMirror)
            .addPath(pathData = addPathNodes(path), fill = SolidColor(Color.Black))
            .build()
}
