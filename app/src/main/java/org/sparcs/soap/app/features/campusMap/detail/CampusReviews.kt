@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package org.sparcs.soap.app.features.campusMap.detail

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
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
import org.sparcs.soap.app.features.campusMap.components.displayName
import org.sparcs.soap.R
import org.sparcs.soap.app.features.campusMap.*
import java.util.Locale

@Composable
internal fun CampusReviews(place: CampusPlace, model: CampusMapViewModel) {
    val reviews = model.reviewsFor(place.id)
    val acceptsReviews = place.category !in setOf(CampusCategory.OlevStop, CampusCategory.Gate, CampusCategory.Parking)
    if (!acceptsReviews && reviews.isEmpty()) return
    var confirmingDelete by rememberSaveable(place.id) { mutableStateOf(false) }
    val mine = reviews.firstOrNull { it.isMine }
    var showAll by rememberSaveable(place.id) { mutableStateOf(false) }
    var selectedPhoto by rememberSaveable(place.id) { mutableStateOf<String?>(null) }
    var editing by rememberSaveable(place.id) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CampusDetailHeading(stringResource(R.string.campus_reviews))
        if (reviews.isNotEmpty()) Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Star, null, tint = MaterialTheme.colorScheme.primary)
            Text(String.format(Locale.getDefault(), "%.1f", reviews.map { it.rating }.average()), style = MaterialTheme.typography.headlineMediumEmphasized)
            Text(stringResource(R.string.campus_review_count, reviews.size), style = MaterialTheme.typography.bodySmall)
        } else Text(stringResource(R.string.campus_review_empty), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 8.dp))
        if (acceptsReviews) CampusRatingPicker(mine?.rating ?: 0) { value ->
            model.saveReview(place.id, value, mine?.text.orEmpty(), mine?.photos.orEmpty())
        }
        if (acceptsReviews) FilledTonalButton(onClick = { editing = true }, shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().testTag("campus-review-write")) {
            Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
            Text(stringResource(if (mine == null) R.string.campus_review_write else R.string.campus_review_edit))
        }
        val photos = reviews.flatMap { it.photos }
        if (photos.isNotEmpty()) {
            Text(stringResource(R.string.campus_place_photos), style = MaterialTheme.typography.titleMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(photos) { uri ->
                    Surface(onClick = { selectedPhoto = uri }, shape = MaterialTheme.shapes.medium) {
                        AsyncImage(uri, stringResource(R.string.campus_place_photos), contentScale = ContentScale.Crop,
                            modifier = Modifier.size(88.dp))
                    }
                }
            }
        }
        CampusReviewList(reviews, model::toggleUpvote, { confirmingDelete = true }, limit = 3)
        if (reviews.isNotEmpty()) TextButton(onClick = { showAll = true }, modifier = Modifier.testTag("campus-all-reviews")) {
            Text(stringResource(R.string.campus_all_reviews))
        }
    }
    if (showAll) androidx.compose.ui.window.Dialog(onDismissRequest = { showAll = false },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().testTag("campus-reviews-screen"), color = MaterialTheme.colorScheme.surfaceContainerLowest) {
            Column(Modifier.systemBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(place.displayName, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                    FilledTonalIconButton(onClick = { showAll = false }, shapes = IconButtonDefaults.shapes()) { Icon(Icons.Rounded.Close, stringResource(R.string.campus_close)) }
                }
                CampusDetailHeading(stringResource(R.string.campus_all_reviews))
                for (rating in 5 downTo 1) {
                    val count = reviews.count { it.rating == rating }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(stringResource(R.string.campus_rating, rating))
                        LinearProgressIndicator(progress = { count.toFloat() / reviews.size.coerceAtLeast(1) },
                            modifier = Modifier.weight(1f))
                        Text(count.toString())
                    }
                }
                CampusReviewList(reviews, model::toggleUpvote, { confirmingDelete = true })
            }
        }
    }
    selectedPhoto?.let { uri ->
        androidx.compose.ui.window.Dialog(onDismissRequest = { selectedPhoto = null }) {
            Surface(shape = MaterialTheme.shapes.extraLarge, color = CardDefaults.cardColors().containerColor) {
                Box {
                    AsyncImage(uri, stringResource(R.string.campus_place_photos), contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp, max = 560.dp))
                    FilledTonalIconButton(shapes = IconButtonDefaults.shapes(), onClick = { selectedPhoto = null }, modifier = Modifier.align(Alignment.TopEnd)) {
                        Icon(Icons.Rounded.Close, stringResource(R.string.campus_close))
                    }
                }
            }
        }
    }
    if (confirmingDelete) AlertDialog(onDismissRequest = { confirmingDelete = false },
        title = { Text(stringResource(R.string.campus_review_delete)) },
        confirmButton = {
            TextButton(onClick = { model.deleteReview(place.id); confirmingDelete = false; editing = false },
                modifier = Modifier.testTag("campus-confirm-delete")) { Text(stringResource(R.string.campus_review_delete)) }
        }, dismissButton = { TextButton(onClick = { confirmingDelete = false }) { Text(stringResource(R.string.campus_cancel)) } })
    if (editing && !confirmingDelete) CampusReviewEditor(place.displayName, mine, onDelete = { confirmingDelete = true }, onDismiss = { editing = false },
        onSave = { rating, text, photos -> model.saveReview(place.id, rating, text, photos); editing = false })
}

@Composable
private fun CampusRatingPicker(rating: Int, editor: Boolean = false, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        for (value in 1..5) {
            ToggleButton(
                checked = rating == value,
                onCheckedChange = { onSelect(value) },
                modifier = Modifier.weight(1f).semantics { role = Role.RadioButton }.testTag(if (editor) "campus-rating-$value" else "campus-quick-rating-$value"),
                contentPadding = PaddingValues(0.dp),
                shapes = when (value) {
                    1 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    5 -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
            ) {
                Icon(if (value <= rating) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    stringResource(R.string.campus_rating, value), Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun CampusReviewEditor(placeName: String, existing: CampusReview?,
    onDelete: () -> Unit, onDismiss: () -> Unit, onSave: (Int, String, List<String>) -> Unit) {
    var rating by rememberSaveable { mutableIntStateOf(existing?.rating ?: 0) }
    var text by rememberSaveable { mutableStateOf(existing?.text ?: "") }
    var photos by rememberSaveable { mutableStateOf(existing?.photos ?: emptyList()) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(5)) { uris ->
        photos = (photos + uris.map { it.toString() }).distinct().take(5)
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    var pendingPhoto by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        val path = pendingPhoto
        pendingPhoto = null
        if (path != null) {
            val file = java.io.File(path)
            if (taken) photos = (photos + android.net.Uri.fromFile(file).toString()).take(5)
            else file.delete()
        }
    }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(placeName, style = MaterialTheme.typography.headlineSmallEmphasized) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.campus_review_prompt), style = MaterialTheme.typography.titleMedium)
                CampusRatingPicker(rating, editor = true) { rating = it }
                OutlinedTextField(text, onValueChange = { text = it.take(1000) }, minLines = 3, maxLines = 6,
                    modifier = Modifier.fillMaxWidth().testTag("campus-review-text"),
                    shape = MaterialTheme.shapes.large, supportingText = { Text("${text.length}/1000") })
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
                    enabled = photos.size < 5) {
                    Icon(Icons.Rounded.AddPhotoAlternate, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.campus_photo_add))
                }
                if (context.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_CAMERA_ANY)) {
                    OutlinedButton(enabled = photos.size < 5, onClick = {
                        val dir = java.io.File(context.cacheDir, "shared_images").apply { mkdirs() }
                        val file = java.io.File.createTempFile("campus-review-", ".jpg", dir)
                        pendingPhoto = file.path
                        try {
                            camera.launch(androidx.core.content.FileProvider.getUriForFile(context,
                                context.packageName + ".fileprovider", file))
                        } catch (_: android.content.ActivityNotFoundException) {
                            file.delete()
                            pendingPhoto = null
                            android.widget.Toast.makeText(context, R.string.campus_camera_unavailable, android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Icon(Icons.Rounded.PhotoCamera, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.campus_take_photo))
                    }
                }
                if (existing != null) TextButton(onClick = onDelete) { Text(stringResource(R.string.campus_review_delete)) }
                Text(stringResource(R.string.campus_review_local), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = { onSave(rating, text, photos) }, enabled = rating > 0,
                shapes = ButtonDefaults.shapes(), modifier = Modifier.testTag("campus-review-save")) {
                Text(stringResource(R.string.campus_review_save))
            }
        }, dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.campus_cancel)) } })
}

@Composable
private fun CampusReviewList(reviews: List<CampusReview>, onUpvote: (String) -> Unit, onDelete: () -> Unit,
    limit: Int = Int.MAX_VALUE) {
    var order by rememberSaveable() { mutableIntStateOf(0) }
    val options = androidx.compose.ui.res.stringArrayResource(R.array.campus_review_order)
    if (reviews.size > 1) Box {
        var expanded by remember { mutableStateOf(false) }
        TextButton(onClick = { expanded = true }) {
            Text(options[order])
            Icon(Icons.Rounded.ArrowDropDown, null)
        }
        DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
            options.forEachIndexed { index, label ->
                DropdownMenuItem(text = { Text(label) }, onClick = { order = index; expanded = false })
            }
        }
    }
    val sorted = when (order) {
        1 -> reviews.sortedByDescending { it.upvotes }
        2 -> reviews.sortedWith(compareByDescending<CampusReview> { it.rating }.thenByDescending { it.upvotes })
        3 -> reviews.sortedWith(compareBy<CampusReview> { it.rating }.thenByDescending { it.upvotes })
        else -> reviews
    }
    sorted.filter { it.text.isNotBlank() || it.photos.isNotEmpty() }.take(limit).forEach { review ->
        Card(Modifier.fillMaxWidth().testTag("campus-review-${review.id}"), shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(review.author, style = MaterialTheme.typography.titleSmall)
                    Text("★ ${review.rating}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                if (review.text.isNotBlank()) Text(review.text, style = MaterialTheme.typography.bodyMedium)
                if (review.photos.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(review.photos) { uri ->
                        AsyncImage(uri, null, contentScale = ContentScale.Crop,
                            modifier = Modifier.size(88.dp).clip(MaterialTheme.shapes.medium))
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { onUpvote(review.id) }) {
                        Icon(if (review.isUpvoted) Icons.Rounded.ThumbUp else Icons.Rounded.ThumbUpOffAlt, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.campus_helpful, review.upvotes))
                    }
                    if (review.isMine) IconButton(onClick = { onDelete() }) {
                        Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.campus_review_delete))
                    }
                }
            }
        }
    }
}
