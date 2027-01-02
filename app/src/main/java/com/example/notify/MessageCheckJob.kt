package com.example.notify

import android.app.job.JobParameters
import android.app.job.JobService
import com.example.data.Conversation
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.Source

/** Looks for new messages while the app is closed. */
class MessageCheckJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        val userId = Firebase.auth.currentUser?.uid ?: return false
        MessageAlerts.query(this, userId).get(Source.SERVER)
            .addOnSuccessListener { snapshot ->
                MessageAlerts.notifyNew(this, snapshot.toObjects(Conversation::class.java), userId)
            }
            .addOnCompleteListener { jobFinished(params, false) }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = false
}
