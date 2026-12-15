package blueSport.tv.Channels

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import blueSport.tv.R
import com.bumptech.glide.Glide

class ChannelAdapter(private val onClick: (Channel) -> Unit) :
    RecyclerView.Adapter<ChannelAdapter.VH>() {

    private var items: List<Channel> = emptyList()

    fun submit(list: List<Channel>) {
        items = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.card_channel, parent, false)
        return VH(view)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])

    override fun getItemCount() = items.size

    inner class VH(itemView: View) : RecyclerView.ViewHolder(itemView) {
        // الـ CardView هو العنصر القابل للنقر (clickable=true) فيجب الربط عليه
        private val card: View = itemView.findViewById(R.id.cardview10)
        private val logo: ImageView = itemView.findViewById(R.id.img_logo_channel)
        private val name: TextView = itemView.findViewById(R.id.name_channel)

        fun bind(channel: Channel) {
            name.text = channel.name

            if (channel.logoUrl.isBlank()) {
                logo.setImageResource(R.drawable.aaa)
            } else {
                var url = channel.logoUrl.trim().replace(" ", "%20")
                if (url.startsWith("//")) url = "https:$url"
                Glide.with(logo)
                    .load(url)
                    .placeholder(R.drawable.aaa)
                    .error(R.drawable.aaa)
                    .centerCrop()
                    .into(logo)
            }

            card.isFocusable = true
            card.isFocusableInTouchMode = false
            card.setOnFocusChangeListener { v, has ->
                v.animate()
                    .scaleX(if (has) 1.08f else 1f)
                    .scaleY(if (has) 1.08f else 1f)
                    .setDuration(150).start()
            }
            card.setOnClickListener { onClick(channel) }
        }
    }
}
