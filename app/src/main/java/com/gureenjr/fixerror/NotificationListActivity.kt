package com.gureenjr.fixerror.services

import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.ktx.auth
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import com.gureenjr.fixerror.adapters.NotificationAdapter
import com.gureenjr.fixerror.R
import com.google.firebase.Timestamp
import com.gureenjr.fixerror.models.NotificationModel
import android.widget.TextView

class NotificationListActivity : AppCompatActivity() {
    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: NotificationAdapter
    private val db = Firebase.firestore
    private val auth = Firebase.auth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_notification_list)

        recyclerView = findViewById(R.id.recyclerViewNotifications)
        recyclerView.layoutManager = LinearLayoutManager(this)
        adapter = NotificationAdapter(mutableListOf())
        recyclerView.adapter = adapter

        fetchNotifications()
    }

    private fun fetchNotifications() {
        val userId = auth.currentUser?.uid ?: return
        val emptyTextView = findViewById<TextView>(R.id.tvEmptyNotifications)

        Log.d("NotificationDebug", "Fetching notifications for userId: $userId")

        db.collection("notification")
            .whereEqualTo("recipientId", userId)
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .get()
            .addOnSuccessListener { snapshot ->
                val notification = snapshot.documents.mapNotNull {
                    Log.d("NotificationDebug", "Doc data: ${it.data}")
                    it.toObject(NotificationModel::class.java)?.copy(id = it.id)
                }
                Log.d("NotificationDebug", "Mapped ${notification.size} notifications into model")
                adapter.setNotifications(notification)

                if (notification.isEmpty()) {
                    emptyTextView.visibility = View.VISIBLE
                    recyclerView.visibility = View.GONE
                } else {
                    emptyTextView.visibility = View.GONE
                    recyclerView.visibility = View.VISIBLE
                }
            }

            .addOnFailureListener { e ->
                Log.e("NotificationDebug", "Failed to fetch notifications: ${e.message}", e)
            }
        ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT) {
            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ): Boolean = false

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val position = viewHolder.adapterPosition
                val deleted = adapter.removeAt(position)

                // Show Snackbar with Undo option
                val rootView = findViewById<RecyclerView>(R.id.recyclerViewNotifications)
                com.google.android.material.snackbar.Snackbar.make(rootView, "Notification deleted", com.google.android.material.snackbar.Snackbar.LENGTH_LONG)
                    .setAction("Undo") {
                        adapter.restoreAt(position, deleted)
                        recyclerView.scrollToPosition(position)
                    }
                    .addCallback(object : com.google.android.material.snackbar.BaseTransientBottomBar.BaseCallback<com.google.android.material.snackbar.Snackbar>() {
                        override fun onDismissed(transientBottomBar: com.google.android.material.snackbar.Snackbar?, event: Int) {
                            if (event != com.google.android.material.snackbar.BaseTransientBottomBar.BaseCallback.DISMISS_EVENT_ACTION) {
                                // Permanently delete only if not undone
                                db.collection("notification").document(deleted.id).delete()
                            }
                        }
                    }).show()
            }
        }).attachToRecyclerView(recyclerView)


    }


}
