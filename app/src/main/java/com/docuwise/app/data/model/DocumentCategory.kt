package com.docuwise.app.data.model

enum class DocumentCategory(
    val id: String,
    val displayName: String,
    val iconName: String
) {
    FINANCE("finance", "Finance", "AccountBalance"),
    LEGAL("legal", "Legal & Contracts", "Gavel"),
    ACADEMICS("academics", "Notes & Study", "School"),
    PERSONAL("personal", "Personal & ID", "Badge"),
    BOOKS("books", "Books & Manuals", "MenuBook"),
    GENERAL("general", "General", "Description");

    companion object {
        fun fromId(id: String): DocumentCategory {
            return entries.find { it.id.equals(id, ignoreCase = true) } ?: GENERAL
        }
    }
}
