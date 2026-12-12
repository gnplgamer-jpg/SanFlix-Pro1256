package com.example.data.firebase

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

enum class OperationType {
    CREATE, UPDATE, DELETE, LIST, GET, WRITE
}

fun handleFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String?
): RuntimeException {
    val user = runCatching { Firebase.auth.currentUser }.getOrNull()
    val diagnostics = buildString {
        append("Firestore ")
        append(operationType.name)
        append(" failed at path='")
        append(path ?: "unknown")
        append("' | uid='")
        append(user?.uid ?: "signed_out")
        append("' | error='")
        append(error.message ?: error.javaClass.simpleName)
        append("'")
    }
    Log.e("SanFlixFirestore", diagnostics, error)
    return RuntimeException(diagnostics, error)
}
