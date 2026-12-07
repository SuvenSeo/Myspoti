package com.music.spotui.widget

import android.app.Activity
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import app.myspoti.engine.R
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The queue widget's card, drawn on the computer: every view [QueueWidget] fills is in the layout
 * (a renamed id would leave that line of the card empty on a launcher), the transport is labelled
 * for TalkBack, and the card renders at its 4x2 size. The image lands in
 * `app/build/outputs/roborazzi/widget-queue.png`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w296dp-h132dp-xhdpi")
class QueueWidgetRenderTest {

    private val ids = listOf(
        R.id.widget_queue_root, R.id.widget_queue_cover, R.id.widget_queue_title, R.id.widget_queue_artist,
        R.id.widget_queue_previous, R.id.widget_queue_play, R.id.widget_queue_next,
        R.id.widget_queue_up_next,
        R.id.widget_queue_row1, R.id.widget_queue_row1_cover, R.id.widget_queue_row1_title, R.id.widget_queue_row1_artist,
        R.id.widget_queue_row2, R.id.widget_queue_row2_cover, R.id.widget_queue_row2_title, R.id.widget_queue_row2_artist,
    )

    private fun card(): View {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val view = activity.layoutInflater.inflate(R.layout.widget_queue, null)
        activity.setContentView(view)
        return view
    }

    /** The card at a 4x2 widget's size on a phone, laid out by hand: the window's own pass is later. */
    private fun laidOut(view: View): View {
        val density = view.resources.displayMetrics.density
        val width = (296 * density).toInt()
        val height = (132 * density).toInt()
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, width, height)
        return view
    }

    /** What [QueueWidget.render] does to the card, without a launcher to hand it to. */
    private fun fill(view: View) {
        view.findViewById<TextView>(R.id.widget_queue_title).text = "Nightcall"
        view.findViewById<TextView>(R.id.widget_queue_artist).text = "Kavinsky · OutRun"
        view.findViewById<TextView>(R.id.widget_queue_up_next).text = "Next up"
        view.findViewById<ImageView>(R.id.widget_queue_row1_cover).setImageResource(R.mipmap.ic_launcher)
        view.findViewById<ImageView>(R.id.widget_queue_row2_cover).setImageResource(R.mipmap.ic_launcher)
        view.findViewById<TextView>(R.id.widget_queue_row1_title).text = "Instant Crush"
        view.findViewById<TextView>(R.id.widget_queue_row1_artist).text = "Daft Punk"
        view.findViewById<TextView>(R.id.widget_queue_row2_title).text = "Genesis"
        view.findViewById<TextView>(R.id.widget_queue_row2_artist).text = "Justice"
    }

    @Test fun everyViewTheProviderFillsIsInTheCard() {
        val view = card()
        for (id in ids) assertNotNull("view $id missing from widget_queue", view.findViewById<View>(id))
    }

    @Test fun theTransportIsLabelledForTalkBack() {
        val view = card()
        for (id in listOf(R.id.widget_queue_previous, R.id.widget_queue_play, R.id.widget_queue_next, R.id.widget_queue_cover)) {
            assertTrue("view $id has no content description", view.findViewById<View>(id).contentDescription?.isNotBlank() == true)
        }
        assertEquals("Open the player", view.findViewById<View>(R.id.widget_queue_cover).contentDescription)
    }

    @Test fun theCardDrawsAtItsFourByTwoSize() {
        val view = laidOut(card().also { fill(it) })
        view.captureRoboImage("build/outputs/roborazzi/widget-queue.png")
    }

    @Test fun thePeekFitsInsideTheCard() {
        val view = laidOut(card().also { fill(it) })
        val row2 = view.findViewById<View>(R.id.widget_queue_row2)
        assertTrue("the second peek row overflows the card (${row2.bottom} > ${view.height})", row2.bottom <= view.height)
        for (id in listOf(R.id.widget_queue_title, R.id.widget_queue_artist, R.id.widget_queue_row1_title, R.id.widget_queue_row2_title)) {
            assertTrue("$id has no width", view.findViewById<View>(id).width > 0)
        }
    }
}
