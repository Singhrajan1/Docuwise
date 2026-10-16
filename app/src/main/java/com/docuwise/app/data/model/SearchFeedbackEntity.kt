package com.docuwise.app.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Stores user feedback on search results (e.g. "Not Relevant" for a query-document pair).
 * Used to suppress irrelevant results in future searches for the same query.
 */
@Entity(tableName = "search_feedback")
data class SearchFeedbackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Stemmed, lowercased normalized query string */
    val queryNormalized: String,
    /** The document ID that the user marked as not relevant */
    val documentId: Long,
    /** Feedback type — currently only "NOT_RELEVANT" */
    val feedbackType: String,
    val timestamp: Long = System.currentTimeMillis()
)
