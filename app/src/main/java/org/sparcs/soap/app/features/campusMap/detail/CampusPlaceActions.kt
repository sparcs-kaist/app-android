package org.sparcs.soap.app.features.campusMap.detail

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import org.sparcs.soap.R
import org.sparcs.soap.app.features.campusMap.CampusPlace

internal class CampusPlaceActions(private val context: Context) {
    private fun link(place: CampusPlace) = "https://map.kakao.com/link/map/${Uri.encode(place.localizedName(context.resources.configuration.locales[0].language))},${place.latitude},${place.longitude}"
    private fun launch(intent: Intent) {
        try { context.startActivity(intent) } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, R.string.campus_no_handler, Toast.LENGTH_SHORT).show()
        }
    }
    fun open(place: CampusPlace) = launch(Intent(Intent.ACTION_VIEW, Uri.parse(link(place))))
    fun directions(start: CampusPlace, end: CampusPlace) {
        val route = Uri.parse("https://map.kakao.com/link/by/walk").buildUpon()
        for (place in listOf(start, end)) {
            route.appendEncodedPath("${Uri.encode(place.localizedName(context.resources.configuration.locales[0].language))},${place.latitude},${place.longitude}")
        }
        launch(Intent(Intent.ACTION_VIEW, route.build()))
    }
    fun call(place: CampusPlace) {
        val number = place.phone?.filter { it.isDigit() || it == '+' }?.takeIf { it.isNotEmpty() } ?: return
        launch(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)))
    }
    fun share(place: CampusPlace) = launch(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "${place.localizedName(context.resources.configuration.locales[0].language)}\n${link(place)}")
    }, context.getString(R.string.campus_share)))
    fun copy(place: CampusPlace) {
        context.getSystemService(ClipboardManager::class.java)
            .setPrimaryClip(ClipData.newPlainText(place.localizedName(context.resources.configuration.locales[0].language), "${place.localizedName(context.resources.configuration.locales[0].language)}\n${link(place)}"))
        Toast.makeText(context, R.string.campus_copied, Toast.LENGTH_SHORT).show()
    }
    fun report(place: CampusPlace) = launch(Intent(Intent.ACTION_SENDTO,
        Uri.parse("mailto:buddy@sparcs.org?subject=${Uri.encode("지도 정보: ${place.localizedName(context.resources.configuration.locales[0].language)}")}&body=${Uri.encode(link(place))}")))
}
