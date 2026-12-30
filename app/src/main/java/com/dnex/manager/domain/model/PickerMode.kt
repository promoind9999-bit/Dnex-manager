package com.dnex.manager.domain.model

data class PickerRequest(
    val active: Boolean = false,
    val mimeType: String = "*/*",
    val allowMultiple: Boolean = false
) {
    val label: String
        get() = when {
            mimeType.startsWith("image/") -> "Select an image"
            mimeType.startsWith("video/") -> "Select a video"
            mimeType.startsWith("audio/") -> "Select an audio file"
            else -> "Select a file"
        }

    fun matches(fileMime: String, isDirectory: Boolean): Boolean {
        if (isDirectory) return true
        if (mimeType.isBlank() || mimeType == "*/*") return true
        val reqPrefix = mimeType.substringBefore('/').lowercase()
        val reqSub = mimeType.substringAfter('/', "*").lowercase()
        val actualPrefix = fileMime.substringBefore('/').lowercase()
        val actualSub = fileMime.substringAfter('/', "*").lowercase()
        return if (reqSub == "*") actualPrefix == reqPrefix else fileMime.equals(mimeType, ignoreCase = true) || (actualPrefix == reqPrefix && actualSub == reqSub)
    }
}
