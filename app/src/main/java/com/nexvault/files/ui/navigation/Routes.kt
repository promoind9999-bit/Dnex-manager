package com.nexvault.files.ui.navigation

import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.ui.graphics.vector.ImageVector
import com.nexvault.files.domain.model.FileTypeFilter

enum class BottomNavTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    HOME("home", "Home", Icons.Rounded.Home),
    FILES("files", "Files", Icons.Rounded.FolderCopy),
    VAULT("vault", "Vault", Icons.Rounded.Lock),
    TOOLS("tools", "Tools", Icons.Rounded.Tune)
}

object Routes {
    const val HOME = "home"
    const val FILES = "files"
    const val VAULT = "vault"
    const val TOOLS = "tools"
    const val TRASH = "trash"
    const val SEARCH = "search?filter={filter}"
    const val IMAGE_VIEWER = "viewer/image?path={path}"
    const val TEXT_VIEWER = "viewer/text?path={path}"
    const val PDF_VIEWER = "viewer/pdf?path={path}"
    const val APK_INSPECTOR = "viewer/apk?path={path}"

    fun search(filter: FileTypeFilter = FileTypeFilter.ALL): String = "search?filter=${filter.name}"
    fun imageViewer(path: String): String = "viewer/image?path=${Uri.encode(path)}"
    fun textViewer(path: String): String = "viewer/text?path=${Uri.encode(path)}"
    fun pdfViewer(path: String): String = "viewer/pdf?path=${Uri.encode(path)}"
    fun apkInspector(path: String): String = "viewer/apk?path=${Uri.encode(path)}"
}
