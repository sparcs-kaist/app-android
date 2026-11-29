package org.sparcs.soap.campusMap

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.google.gson.Gson
import com.kakao.vectormap.KakaoMapSdk
import org.sparcs.soap.BuildConfig
import org.sparcs.soap.app.features.campusMap.CampusMapScreen
import org.sparcs.soap.app.features.campusMap.CampusMapData
import org.sparcs.soap.app.features.campusMap.CampusMapViewModel
import org.sparcs.soap.app.features.campusMap.CampusOfflineRouter
import org.sparcs.soap.app.theme.ui.Theme

/** Debug-only launcher for UI development; does not create or modify a login session. */
class CampusMapPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        KakaoMapSdk.init(this, BuildConfig.KAKAO_MAP_KEY)
        val model = ViewModelProvider(this, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val data = assets.open("campus-map.json").bufferedReader().use { Gson().fromJson(it, CampusMapData::class.java) }
                return CampusMapViewModel(data, fetchWalk = CampusOfflineRouter(assets).forPlaces(data.places)) as T
            }
        })[CampusMapViewModel::class.java]
        setContent {
            Theme {
                CampusMapScreen(model, onClose = { finish() })
            }
        }
    }
}
