package blueSport.tv.Channels

import android.content.Context
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import blueSport.tv.R

data class CategoryItem(val id: Int, val name: String)

class CategoryAdapter(private val onClick: (CategoryItem) -> Unit) :
    RecyclerView.Adapter<CategoryAdapter.VH>() {

    private var items: List<CategoryItem> = emptyList()
    var selectedId: Int = ALL_CATEGORY_ID

    fun submit(list: List<CategoryItem>, selectedId: Int) {
        this.items = list
        this.selectedId = selectedId
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.card_department, parent, false)
        return VH(view)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])

    override fun getItemCount() = items.size

    inner class VH(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val container: View = itemView.findViewById(R.id.container)
        private val name: TextView = itemView.findViewById(R.id.department_name)

        fun bind(item: CategoryItem) {
            val selected = item.id == selectedId
            name.text = item.name
            itemView.isSelected = selected
            container.setBackgroundResource(
                if (selected) R.drawable.department_selected
                else R.drawable.department_normal
            )
            name.setTextColor(
                attrColor(itemView.context,
                    if (selected) R.attr.cDepartmentTextSelected
                    else R.attr.cDepartmentTextNormal)
            )
            itemView.setOnClickListener { onClick(item) }
        }
    }

    private fun attrColor(ctx: Context, attr: Int): Int {
        val tv = TypedValue()
        ctx.theme.resolveAttribute(attr, tv, true)
        return tv.data
    }
}