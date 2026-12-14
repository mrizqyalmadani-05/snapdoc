package com.rizqy.docscanner.presentation.navigation

object Routes {
    const val HOME = "home"
    const val SETTINGS = "settings"
    const val SCAN = "scan/{documentId}"
    const val EDITOR = "editor/{documentId}"
    const val DETAIL = "detail/{documentId}"

    fun scan(documentId: Long): String = "scan/$documentId"
    fun editor(documentId: Long): String = "editor/$documentId"
    fun detail(documentId: Long): String = "detail/$documentId"
}
