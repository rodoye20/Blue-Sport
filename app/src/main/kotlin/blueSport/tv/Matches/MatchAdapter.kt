package blueSport.tv.Matches

import android.content.Context
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import blueSport.tv.R
import com.bumptech.glide.Glide

class MatchAdapter(private val onClick: (Match) -> Unit) :
    RecyclerView.Adapter<MatchAdapter.VH>() {

    private var items: List<Match> = emptyList()

    fun submit(list: List<Match>) {
        items = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.card_match, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])

    override fun getItemCount() = items.size

    inner class VH(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val cup: TextView = itemView.findViewById(R.id.cup)
        private val status: TextView = itemView.findViewById(R.id.status)
        private val logoA: ImageView = itemView.findViewById(R.id.logo_a)
        private val teamA: TextView = itemView.findViewById(R.id.team_a)
        private val logoB: ImageView = itemView.findViewById(R.id.logo_b)
        private val teamB: TextView = itemView.findViewById(R.id.team_b)
        private val score: TextView = itemView.findViewById(R.id.score)
        private val gameTime: TextView = itemView.findViewById(R.id.game_time)
        private val channel: TextView = itemView.findViewById(R.id.channel)

        fun bind(match: Match) {
            val ctx = itemView.context

            cup.text = match.competitionName
            teamA.text = match.homeTeam?.name ?: "—"
            teamB.text = match.awayTeam?.name ?: "—"

            loadLogo(logoA, match.homeTeam?.logo)
            loadLogo(logoB, match.awayTeam?.logo)

            if (match.hasScore) {
                score.text = "${match.homeTeam!!.score} - ${match.awayTeam!!.score}"
                score.setTextColor(attrColor(ctx, R.attr.cTextPrimary))
                score.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            } else {
                score.text = match.time
                score.setTextColor(attrColor(ctx, R.attr.cAccent))
                score.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
            }

            // game_time (دقيقة المباراة الحية)
            if (match.isLive && match.gameTimeDisplay.isNotEmpty()) {
                gameTime.text = "${match.gameTimeDisplay}'"
                gameTime.visibility = View.VISIBLE
            } else {
                gameTime.visibility = View.GONE
            }

            // status
            val (statusText, statusColor) = when {
                match.isLive -> ctx.getString(R.string.status_live) to liveRedColor(ctx)
                match.isUpcoming -> ctx.getString(R.string.status_upcoming) to attrColor(ctx, R.attr.cAccent)
                else -> ctx.getString(R.string.status_finished) to attrColor(ctx, R.attr.cTextSecondary)
            }
            status.text = statusText
            status.setTextColor(statusColor)

            // channel names
            val channelNames = match.tvNetworks
                .mapNotNull { it.name.trim().takeIf { n -> n.isNotEmpty() } }
            if (channelNames.isNotEmpty()) {
                channel.text = channelNames.joinToString(" • ")
                channel.visibility = View.VISIBLE
            } else {
                channel.visibility = View.GONE
            }

            itemView.isFocusable = true
            itemView.isFocusableInTouchMode = false
            itemView.setOnFocusChangeListener { v, has ->
                v.animate()
                    .scaleX(if (has) 1.05f else 1f)
                    .scaleY(if (has) 1.05f else 1f)
                    .setDuration(150).start()
            }
            itemView.setOnClickListener { onClick(match) }
        }

        private fun loadLogo(imageView: ImageView, url: String?) {
            if (url.isNullOrEmpty()) {
                imageView.setImageResource(R.drawable.logo)
                return
            }
            Glide.with(imageView)
                .load(url)
                .placeholder(R.drawable.aaa)
                .error(R.drawable.aaa)
                .into(imageView)
        }

        private fun attrColor(ctx: Context, attr: Int): Int {
            val tv = TypedValue()
            ctx.theme.resolveAttribute(attr, tv, true)
            return tv.data
        }

        private fun liveRedColor(ctx: Context): Int = try {
            ctx.getColor(R.color.live_red)
        } catch (e: Exception) {
            0xFFFF4D4D.toInt()
        }
    }
}
