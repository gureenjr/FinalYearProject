import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import com.gureenjr.fixerror.Review
import com.gureenjr.fixerror.databinding.ItemReviewBinding

class ReviewsAdapter(private val reviews: List<Review>) :
    RecyclerView.Adapter<ReviewsAdapter.ViewHolder>() {

    class ViewHolder(private val binding: ItemReviewBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(review: Review) {
            binding.apply {
                ratingBar.rating = review.rating.toFloat()
                tvReviewText.text = review.text ?: "No review text"

                // Set default first
                tvUserName.text = "Loading..."

                // Fetch username with error handling
                Firebase.firestore.collection("users").document(review.userId)
                    .get()
                    .addOnSuccessListener { doc ->
                        tvUserName.text = doc.getString("name") ?: "Anonymous"
                    }
                    .addOnFailureListener {
                        tvUserName.text = "User"
                    }
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemReviewBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(reviews[position])
    }

    override fun getItemCount() = reviews.size
}