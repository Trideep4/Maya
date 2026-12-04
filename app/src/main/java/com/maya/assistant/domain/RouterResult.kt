package com.maya.assistant.domain

sealed class RouterResult {
    data class Reply(val text: String) : RouterResult()
    /** The first permission in the list is the required one; the others are optional. */
    data class NeedPermission(val permissions: List<String>, val message: String) : RouterResult()
}
