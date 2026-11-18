@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package org.sparcs.soap.app.features.campusMap.detail

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import org.sparcs.soap.R
import org.sparcs.soap.app.features.campusMap.*
import java.util.Locale

@Composable
internal fun CampusReviews(place: CampusPlace, model: CampusMapViewModel) {
    val reviews = model.reviewsFor(place.id)
    val mine = reviews.firstOrNull { it.isMine }
    var editing by rememberSaveable(place.id) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.campus_reviews), style = MaterialTheme.typography.titleLarge)
        if (reviews.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Star, null, tint = MaterialTheme.colorScheme.primary)
            Text(String.format(Locale.getDefault(), "%.1f", reviews.map { it.rating }.average()), style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.campus_review_count, reviews.size), style = MaterialTheme.typography.bodySmall)
        } else Text(stringResource(R.string.campus_review_empty), style = MaterialTheme.typography.bodyMedium)
        FilledTonalButton(onClick = { editing = true }, shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().testTag("campus-review-write")) {
            Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
            Text(stringResource(if (mine == null) R.string.campus_review_write else R.string.campus_review_edit))
        }
        reviews.forEach { review ->
            Card(Modifier.fillMaxWidth().testTag("campus-review-${review.id}")) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(review.author, style = MaterialTheme.typography.titleSmall)
                        Text("★ ${review.rating}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(review.text, style = MaterialTheme.typography.bodyMedium)
                    if (review.photos.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(review.photos) { uri ->
                            AsyncImage(uri, null, contentScale = ContentScale.Crop,
                                modifier = Modifier.size(88.dp).clip(MaterialTheme.shapes.medium))
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { model.toggleUpvote(review.id) }) {
                            Icon(if (review.isUpvoted) Icons.Rounded.ThumbUp else Icons.Rounded.ThumbUpOffAlt, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.campus_helpful, review.upvotes))
                        }
                        if (review.isMine) IconButton(onClick = { model.deleteReview(place.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.campus_review_delete))
                        }
                    }
                }
            }
        }
    }
    if (editing) CampusReviewEditor(place.name, mine, model.data.isPreview, onDismiss = { editing = false },
        onSave = { rating, text, photos -> model.saveReview(place.id, rating, text, photos); editing = false })
}

@Composable
private fun CampusReviewEditor(placeName: String, existing: CampusReview?, preview: Boolean,
    onDismiss: () -> Unit, onSave: (Int, String, List<String>) -> Unit) {
    var rating by rememberSaveable { mutableIntStateOf(existing?.rating ?: 0) }
    var text by rememberSaveable { mutableStateOf(existing?.text ?: "") }
    var photos by rememberSaveable { mutableStateOf(existing?.photos ?: emptyList()) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(3)) { uris ->
        photos = (photos + uris.map { it.toString() }).distinct().take(3)
    }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(placeName) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.campus_review_prompt), style = MaterialTheme.typography.titleMedium)
                Row {
                    (1..5).forEach { value ->
                        IconButton(onClick = { rating = value }, modifier = Modifier.weight(1f).testTag("campus-rating-$value")) {
                            Icon(if (value <= rating) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                stringResource(R.string.campus_rating, value), tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                OutlinedTextField(text, onValueChange = { text = it.take(1000) }, minLines = 3, maxLines = 6,
                    modifier = Modifier.fillMaxWidth().testTag("campus-review-text"),
                    supportingText = { Text("${text.length}/1000") })
                if (photos.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(photos) { uri ->
                        Box {
                            AsyncImage(uri, null, contentScale = ContentScale.Crop,
                                modifier = Modifier.size(80.dp).clip(MaterialTheme.shapes.medium))
                            FilledTonalIconButton(onClick = { photos = photos - uri }, modifier = Modifier.align(Alignment.TopEnd).size(32.dp)) {
                                Icon(Icons.Rounded.Close, stringResource(R.string.campus_photo_remove), Modifier.size(16.dp))
                            }
                        }
                    }
                }
                OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = photos.size < 3) {
                    Icon(Icons.Rounded.AddPhotoAlternate, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.campus_photo_add))
                }
                if (preview) Text(stringResource(R.string.campus_review_preview), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = { onSave(rating, text, photos) }, enabled = rating > 0 && text.isNotBlank(),
                shapes = ButtonDefaults.shapes(), modifier = Modifier.testTag("campus-review-save")) {
                Text(stringResource(R.string.campus_review_save))
            }
        }, dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.campus_cancel)) } })
}
