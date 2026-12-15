package blueSport.tv.Matches

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import androidx.recyclerview.widget.RecyclerView
import blueSport.tv.R

/* ============ View يرسم الهيكل + الشيمر ============ */
class ShimmerSkeletonView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private val dp = resources.displayMetrics.density
    private val rects = ArrayList<RectF>(8)

    // لون الأعمدة الداخلية = لون الـ stroke في الثيم (متباين مع cCardBg)
    private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = resolveAttrColor(R.attr.cCardStroke, 0xFF2A2A2A.toInt())
        style = Paint.Style.FILL
    }

    // الشيمر = أبيض شفاف
    private val shimmerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private var animator: ValueAnimator? = null
    private var progress = 0f
    private val corner = 6 * dp

    init {
        // خلفية البطاقة (نفس bg_card في card_match.xml)
        setBackgroundResource(R.drawable.bg_card)
    }

    private fun resolveAttrColor(attr: Int, fallback: Int): Int {
        val tv = TypedValue()
        return if (context.theme.resolveAttribute(attr, tv, true)) tv.data else fallback
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(w, (140 * dp).toInt())
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        buildShapes(w.toFloat())
        startShimmer()
    }

    private fun buildShapes(w: Float) {
        rects.clear()
        val pad = 14 * dp

        // ===== Header row (بطولة + حالة) =====
        val headerY = pad
        val headerH = 12 * dp
        rects.add(RectF(pad, headerY, pad + 90 * dp, headerY + headerH))
        rects.add(RectF(w - pad - 50 * dp, headerY, w - pad, headerY + headerH))

        // ===== Teams row (logo + اسم + نتيجة) =====
        val teamsTop = headerY + headerH + 12 * dp
        val logoSize = 46 * dp
        val nameTop = teamsTop + logoSize + 6 * dp
        val nameH = 14 * dp

        // الفريق A
        val cA = w * 0.25f
        rects.add(RectF(cA - logoSize / 2, teamsTop, cA + logoSize / 2, teamsTop + logoSize))
        rects.add(RectF(cA - 42 * dp, nameTop, cA + 42 * dp, nameTop + nameH))

        // النتيجة (وسط)
        val cS = w * 0.5f
        rects.add(
            RectF(cS - 38 * dp, teamsTop + 8 * dp, cS + 38 * dp, teamsTop + 8 * dp + 30 * dp)
        )

        // الفريق B
        val cB = w * 0.75f
        rects.add(RectF(cB - logoSize / 2, teamsTop, cB + logoSize / 2, teamsTop + logoSize))
        rects.add(RectF(cB - 42 * dp, nameTop, cB + 42 * dp, nameTop + nameH))

        // ===== Channel row =====
        val chTop = nameTop + nameH + 10 * dp
        rects.add(RectF(w * 0.30f, chTop, w * 0.70f, chTop + 12 * dp))
    }

    private fun startShimmer() {
        animator?.cancel()
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1300
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()

        // 1) الأعمدة الأساسية
        for (r in rects) {
            canvas.drawRoundRect(r, corner, corner, basePaint)
        }

        // 2) الشيمر المتحرك
        val sw = w * 0.55f
        val startX = -sw + (w + sw) * progress
        shimmerPaint.shader = LinearGradient(
            startX, 0f, startX + sw, 0f,
            intArrayOf(0x00FFFFFF, 0x66FFFFFF, 0x00FFFFFF),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        for (r in rects) {
            canvas.drawRoundRect(r, corner, corner, shimmerPaint)
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        animator?.cancel()
        animator = null
    }
}

/* ============ Adapter للـ Skeleton ============ */
class SkeletonMatchAdapter(private val count: Int = 6) :
    RecyclerView.Adapter<SkeletonMatchAdapter.VH>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val ctx = parent.context
        val margin = (5 * ctx.resources.displayMetrics.density).toInt() // نفس margin card_match
        val v = ShimmerSkeletonView(ctx)
        v.layoutParams = RecyclerView.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(margin, margin, margin, margin) }
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {}

    override fun getItemCount() = count

    class VH(view: View) : RecyclerView.ViewHolder(view)
}