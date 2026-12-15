package blueSport.tv.Channels

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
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
import java.lang.ref.WeakReference

/* ==================== Shared Shimmer Driver (animator واحد فقط) ==================== */
internal object ShimmerDriver {
    interface ShimmerAware {
        fun onShimmerFrame()
    }

    private val clients = ArrayList<WeakReference<ShimmerAware>>()
    private var animator: ValueAnimator? = null

    @Volatile
    var progress: Float = 0f
        private set

    fun attach(client: ShimmerAware) {
        clients.add(WeakReference(client))
        ensureRunning()
    }

    fun detach(client: ShimmerAware) {
        clients.removeAll { it.get() === client || it.get() == null }
        if (clients.none { it.get() != null }) stop()
    }

    private fun ensureRunning() {
        if (animator?.isRunning == true) return
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1300
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                progress = it.animatedValue as Float
                val snapshot = clients.toList()
                for (ref in snapshot) ref.get()?.onShimmerFrame()
            }
            start()
        }
    }

    private fun stop() {
        animator?.cancel()
        animator = null
    }
}

/* ==================== Base class للـ skeleton views ==================== */
abstract class BaseShimmerSkeletonView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs), ShimmerDriver.ShimmerAware {

    protected val dp = resources.displayMetrics.density

    protected val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = resolveAttrColor(R.attr.cCardStroke, 0xFFD0D7DE.toInt())
        style = Paint.Style.FILL
    }

    protected val shimmerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    // ✅ مصفوفات ثابتة (بدون allocations في onDraw)
    private val shimmerColors = intArrayOf(0x00FFFFFF, 0x66FFFFFF, 0x00FFFFFF)
    private val shimmerStops = floatArrayOf(0f, 0.5f, 1f)
    private val shaderMatrix = Matrix()

    private var shader: LinearGradient? = null
    private var shimmerWidth = 0f

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)

        // ✅ إنشاء الـ shader مرة واحدة فقط
        shimmerWidth = w * 0.6f
        shader = LinearGradient(
            0f, 0f, shimmerWidth, 0f,
            shimmerColors, shimmerStops,
            Shader.TileMode.CLAMP
        )
        shimmerPaint.shader = shader

        onShapesBuilt(w, h)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        ShimmerDriver.attach(this)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        ShimmerDriver.detach(this)
    }

    override fun onShimmerFrame() {
        invalidate()
    }

    /** يُستدعى كل frame — نحسب هنا الإزاحة ونطبقها على الـ shader */
    protected fun applyShimmerOffset(): Float {
        val w = width.toFloat()
        val startX = -shimmerWidth + (w + shimmerWidth) * ShimmerDriver.progress
        shaderMatrix.setTranslate(startX, 0f)
        shader?.setLocalMatrix(shaderMatrix)
        return startX
    }

    protected fun resolveAttrColor(attr: Int, fallback: Int): Int {
        val tv = TypedValue()
        return if (context.theme.resolveAttribute(attr, tv, true)) tv.data else fallback
    }

    protected abstract fun onShapesBuilt(w: Int, h: Int)
}

/* ==================== Category Skeleton (Pill) ==================== */
class ShimmerCategorySkeletonView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : BaseShimmerSkeletonView(context, attrs) {

    private val corner = 10 * dp
    private val rect = RectF()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(w, (40 * dp).toInt())
    }

    override fun onShapesBuilt(w: Int, h: Int) {
        rect.set(0f, 0f, w.toFloat(), h.toFloat())
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        applyShimmerOffset()

        canvas.drawRoundRect(rect, corner, corner, basePaint)
        canvas.drawRoundRect(rect, corner, corner, shimmerPaint)
    }
}

class SkeletonCategoryAdapter : RecyclerView.Adapter<SkeletonCategoryAdapter.VH>() {

    private val widthsDp = intArrayOf(80, 100, 90, 110, 85, 95)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val ctx = parent.context
        val endMarginPx = (8 * ctx.resources.displayMetrics.density).toInt()
        val v = ShimmerCategorySkeletonView(ctx)
        v.layoutParams = RecyclerView.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { setMarginEnd(endMarginPx) }
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val ctx = holder.itemView.context
        val widthPx = (widthsDp[position % widthsDp.size] *
                ctx.resources.displayMetrics.density).toInt()
        val lp = holder.itemView.layoutParams
        lp.width = widthPx
        holder.itemView.layoutParams = lp
    }

    override fun getItemCount() = widthsDp.size

    class VH(view: View) : RecyclerView.ViewHolder(view)
}

/* ==================== Channel Skeleton (Card) ==================== */
class ShimmerChannelSkeletonView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : BaseShimmerSkeletonView(context, attrs) {

    private val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = resolveAttrColor(R.attr.cCardSurface, 0xFFF1F1F1.toInt())
        style = Paint.Style.FILL
    }

    private val cardCorner = 10 * dp
    private val barCorner = 6 * dp
    private val imageRect = RectF()
    private val nameRect = RectF()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(w, (120 * dp).toInt())
    }

    override fun onShapesBuilt(w: Int, h: Int) {
        imageRect.set(0f, 0f, w.toFloat(), h.toFloat())

        val nameW = w * 0.5f
        val nameH = 14 * dp
        val bottomMargin = 10 * dp
        val nameY = h - bottomMargin - nameH
        nameRect.set((w - nameW) / 2f, nameY, (w + nameW) / 2f, nameY + nameH)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        applyShimmerOffset()

        canvas.drawRoundRect(imageRect, cardCorner, cardCorner, basePaint)
        canvas.drawRoundRect(nameRect, barCorner, barCorner, namePaint)

        canvas.drawRoundRect(imageRect, cardCorner, cardCorner, shimmerPaint)
        canvas.drawRoundRect(nameRect, barCorner, barCorner, shimmerPaint)
    }
}

class SkeletonChannelAdapter(private val count: Int) : RecyclerView.Adapter<SkeletonChannelAdapter.VH>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val ctx = parent.context
        val margin = (5 * ctx.resources.displayMetrics.density).toInt()
        val v = ShimmerChannelSkeletonView(ctx)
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