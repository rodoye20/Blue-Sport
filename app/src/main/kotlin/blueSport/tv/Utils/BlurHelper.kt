package blueSport.tv.Utils

import android.graphics.drawable.Drawable
import eightbitlab.com.blurview.BlurTarget
import eightbitlab.com.blurview.BlurView

object BlurHelper {

    fun apply(
        blurView: BlurView,
        blurTarget: BlurTarget,
        background: Drawable?,
        radius: Float = 25f,
        overlayColor: Int
    ) {
        blurView.setupWith(blurTarget, 6f, false)
            .setFrameClearDrawable(background)
            .setBlurRadius(radius)
            .setOverlayColor(overlayColor)
            .setBlurAutoUpdate(true)

        blurView.clipToOutline = true
    }
}