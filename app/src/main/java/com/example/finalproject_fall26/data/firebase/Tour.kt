package com.example.finalproject_fall26.data.firebase

import com.google.firebase.firestore.DocumentId

/**
 * One document in the Firestore "tours" collection.
 * Every field needs a default value: Firestore creates the object with an empty
 * constructor and then fills in the fields.
 */

//The shape of what you store
//Used by ViewModels and screens
data class Tour(
    //@DocumentId: makes Firestore put the document's id into id when reading. When writing, it's ignored, because Firestore generates the id itself.
    //fees, rentMonthly, petPolicy, and the like might not be mentioned in the tour. "Not mentioned" (null) is different from "zero" or "empty"
    @DocumentId val id: String = "",       // filled automatically with the document's id when reading
    val propertyName: String = "",
    val createdAt: Long = 0L,              // System.currentTimeMillis() when saved
    val transcript: String = "",
    val summary: String = "",
    val rentMonthly: Double? = null,
    val deposit: Double? = null,
    val fees: String? = null,
    val leaseLengthMonths: Int? = null,
    val petPolicy: String? = null,
    val parking: String? = null,
    val agentContact: String? = null,
    val keyDates: List<KeyDate> = emptyList()
)

data class KeyDate(
    val date: String = "",          // "YYYY-MM-DD"
    val description: String = "",
    val type: String = ""           // signing_deadline, application_due, move_in, other
)