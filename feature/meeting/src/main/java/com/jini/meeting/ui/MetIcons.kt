package com.jini.meeting.ui

import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * 지니회의가 쓰는 아이콘 가운데 표준(material-icons-core)에 없는 것들.
 *
 * 예전에는 material-icons-extended(수만 개 아이콘)를 통째로 넣었지만, 통합 앱에서는 APK 와
 * dex 가 커져서 실제로 쓰는 몇 개만 여기서 직접 그립니다(모양은 같은 계열로 단순화).
 */
object MetIcons {

    val Mic: ImageVector by lazy {
        materialIcon(name = "Jini.Mic") {
            materialPath {
                moveTo(9f, 3f); arcTo(3f, 3f, 0f, false, true, 15f, 3f)
                lineTo(15f, 11f); arcTo(3f, 3f, 0f, false, true, 9f, 11f)
                close()
                moveTo(11f, 14f); lineTo(13f, 14f); lineTo(13f, 19f); lineTo(11f, 19f); close()
                moveTo(7f, 19f); lineTo(17f, 19f); lineTo(17f, 21f); lineTo(7f, 21f); close()
            }
        }
    }

    val Pause: ImageVector by lazy {
        materialIcon(name = "Jini.Pause") {
            materialPath {
                moveTo(6.5f, 5f); lineTo(10f, 5f); lineTo(10f, 19f); lineTo(6.5f, 19f); close()
                moveTo(14f, 5f); lineTo(17.5f, 5f); lineTo(17.5f, 19f); lineTo(14f, 19f); close()
            }
        }
    }

    val Stop: ImageVector by lazy {
        materialIcon(name = "Jini.Stop") {
            materialPath {
                moveTo(7f, 7f); lineTo(17f, 7f); lineTo(17f, 17f); lineTo(7f, 17f); close()
            }
        }
    }

    val Download: ImageVector by lazy {
        materialIcon(name = "Jini.Download") {
            materialPath {
                moveTo(11f, 3f); lineTo(13f, 3f); lineTo(13f, 12f); lineTo(11f, 12f); close()
                moveTo(12f, 16f); lineTo(7f, 11f); lineTo(8.6f, 9.4f); lineTo(12f, 12.8f)
                lineTo(15.4f, 9.4f); lineTo(17f, 11f); close()
                moveTo(4f, 18f); lineTo(20f, 18f); lineTo(20f, 20f); lineTo(4f, 20f); close()
            }
        }
    }

    val ContentCopy: ImageVector by lazy {
        materialIcon(name = "Jini.ContentCopy") {
            materialPath {
                moveTo(9f, 9f); lineTo(20f, 9f); lineTo(20f, 20f); lineTo(9f, 20f); close()
                moveTo(11f, 11f); lineTo(11f, 18f); lineTo(18f, 18f); lineTo(18f, 11f); close()
                moveTo(4f, 4f); lineTo(16f, 4f); lineTo(16f, 7f); lineTo(14f, 7f); lineTo(14f, 6f)
                lineTo(6f, 6f); lineTo(6f, 14f); lineTo(7f, 14f); lineTo(7f, 16f); lineTo(4f, 16f); close()
            }
        }
    }

    val Save: ImageVector by lazy {
        materialIcon(name = "Jini.Save") {
            materialPath {
                moveTo(4f, 4f); lineTo(17f, 4f); lineTo(20f, 7f); lineTo(20f, 20f); lineTo(4f, 20f); close()
                moveTo(9f, 5.5f); lineTo(9f, 10f); lineTo(15f, 10f); lineTo(15f, 5.5f); close()
                moveTo(7f, 13f); lineTo(17f, 13f); lineTo(17f, 18.5f); lineTo(7f, 18.5f); close()
            }
        }
    }
}
