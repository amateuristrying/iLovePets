package com.ilovepets.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.ilovepets.app.data.DiscoveryMode
import com.ilovepets.app.data.Profile
import com.ilovepets.app.data.Role
import com.ilovepets.app.data.speciesOptions
import com.ilovepets.app.data.readProfilePhoto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun BackButton(onBack: () -> Unit) {
    IconButton(onClick = onBack, modifier = Modifier.semantics { contentDescription = "Back" }) {
        Symbol("back", Ink, Modifier.size(28.dp))
    }
}

@Composable
private fun FormPage(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 500.dp).fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(15.dp),
        ) { content() }
    }
}

@Composable
private fun Title(text: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(text, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Quiet, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
internal fun AuthPage(
    role: Role?,
    mode: DiscoveryMode,
    state: PetsState,
    model: PetsViewModel,
    onBack: () -> Unit,
    alternate: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    FormPage {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BackButton(onBack)
            Wordmark(29)
        }
        Title(
            if (role == null) "Welcome back" else "Create your account",
            when (role) {
                Role.OWNER -> if (mode == DiscoveryMode.PLAYMATES) "Find a playmate for your pet."
                    else "Start finding care for your pet."
                Role.CARETAKER -> "Start meeting pet owners who need your help."
                null -> "Sign in to pick up where you left off."
            },
        )
        if (model.demo) Text("Demo accounts are stored on this device.", color = Quiet)
        if (role != null) Field("Your name", name) { if (it.length <= 60) name = it }
        Field("Email address", email, keyboard = KeyboardType.Email) { if (it.length <= 254) email = it }
        OutlinedTextField(
            value = password, onValueChange = { if (it.length <= 128) password = it },
            label = { Text("Password") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            shape = FieldShape,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = { TextButton(onClick = { visible = !visible }) { Text(if (visible) "Hide" else "Show") } },
            supportingText = if (role == null) null else { { Text("Use at least 12 characters.") } },
        )
        ErrorText(state.error)
        val filled = email.isNotBlank() && password.isNotEmpty() && (role == null || name.isNotBlank())
        PrimaryButton(
            if (state.busy) "Please wait…" else if (role == null) "Sign In" else "Create Account",
            { model.authenticate(name, email, password, role, mode) },
            enabled = filled && !state.busy, arrow = true,
        )
        TextButton(onClick = alternate, enabled = !state.busy) {
            Text(if (role == null) "Create an account" else "Already have an account? Sign In")
        }
    }
}

@Composable
internal fun ErrorText(message: String?) {
    if (message != null) Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun Field(
    label: String,
    value: String,
    keyboard: KeyboardType = KeyboardType.Text,
    lines: Int = 1,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value, onChange, label = { Text(label) }, modifier = Modifier.fillMaxWidth(),
        singleLine = lines == 1, minLines = lines, maxLines = lines + 2,
        shape = FieldShape,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EditProfile(
    profile: Profile,
    state: PetsState,
    leading: @Composable () -> Unit,
    onSave: (Profile) -> Unit,
) {
    var name by rememberSaveable(profile.id) { mutableStateOf(profile.name) }
    var city by rememberSaveable(profile.id) { mutableStateOf(profile.city) }
    var pet by rememberSaveable(profile.id) { mutableStateOf(profile.pet) }
    var bio by rememberSaveable(profile.id) { mutableStateOf(profile.bio) }
    var species by rememberSaveable(profile.id) { mutableStateOf(ArrayList(profile.species)) }
    var playmates by rememberSaveable(profile.id) { mutableStateOf(profile.playmatesEnabled) }
    var care by rememberSaveable(profile.id) { mutableStateOf(profile.careEnabled) }
    var photo by rememberSaveable(profile.id) { mutableStateOf(profile.photo) }
    var loadingPhoto by remember { mutableStateOf(false) }
    var photoError by remember { mutableStateOf<String?>(null) }
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            loadingPhoto = true
            photoError = null
            scope.launch {
                try {
                    photo = withContext(Dispatchers.IO) { readProfilePhoto(resolver, uri) }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    photoError = "Couldn’t open this photo. Try a different image."
                } finally {
                    loadingPhoto = false
                }
            }
        }
    }
    val owner = profile.role == Role.OWNER
    val updated = profile.copy(
        name = name.trim(), city = city.trim(), pet = pet.trim(), bio = bio.trim(),
        species = species.toSet(), photo = photo, playmatesEnabled = owner && playmates, careEnabled = !owner || care,
    )
    FormPage {
        leading()
        Title(
            if (profile.complete) "Edit your profile" else if (owner) "Tell us about your pet" else "Make yourself known",
            if (owner) "Share your pet’s personality and routine."
            else "Show pet owners what you can help with.",
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Portrait(updated, Modifier.size(60.dp).clip(CircleShape))
            TextButton(
                enabled = !loadingPhoto && !state.busy,
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            ) { Text(if (loadingPhoto) "Opening photo…" else if (photo.isEmpty()) "Add Photo" else "Change Photo") }
            if (photo.isNotEmpty()) TextButton(enabled = !loadingPhoto && !state.busy, onClick = { photo = "" }) {
                Text("Remove")
            }
        }
        ErrorText(photoError)
        Field("Your name", name) { if (it.length <= 60) name = it }
        Field("City", city) { if (it.length <= 60) city = it }
        if (owner) Field("Pet’s name", pet) { if (it.length <= 60) pet = it }
        Text(if (owner) "Pet type" else "Pets you care for", fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            speciesOptions.forEach { option ->
                FilterChip(selected = option in species, onClick = {
                    species = ArrayList(if (option in species) species - option else species + option)
                }, label = { Text(option) })
            }
        }
        Field(if (owner) "About your pet" else "Experience and availability", bio, lines = 3) {
            if (it.length <= 600) bio = it
        }
        if (owner) {
            DiscoveryPreference("Show my pet to caretakers", "Let caretakers see your pet in Care.",
                care, !state.busy) { care = it }
            DiscoveryPreference("Show my pet in Playmates", "Let other pet owners see your pet in Playmates.",
                playmates, !state.busy) { playmates = it }
        }
        ErrorText(state.error)
        PrimaryButton(
            if (state.busy) "Saving…" else if (profile.complete) "Save Changes" else "Start Discovering",
            { onSave(updated) }, enabled = !state.busy && !loadingPhoto && updated.complete && updated.name.length >= 2,
            arrow = !profile.complete,
        )
    }
}

@Composable
private fun DiscoveryPreference(
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().toggleable(
            value = checked, enabled = enabled, role = androidx.compose.ui.semantics.Role.Switch,
            onValueChange = onChange,
        ).padding(vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(description, color = Quiet, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

/** One field shape for every form in the app. */
internal val FieldShape = RoundedCornerShape(16.dp)
