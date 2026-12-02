package com.esteban.notekeeperapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.esteban.notekeeperapp.ui.theme.NoteKeeperAppTheme
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            NoteKeeperAppTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavigator()
                }
            }
        }
    }
}

/**
 * Estructura de datos de una nota almacenada en Cloud Firestore.
 * Los valores por defecto permiten deserializar documentos cómodamente.
 */
data class NoteModel(
    val id: String = "",
    val title: String = "",
    val content: String = ""
)

/**
 * Controlador principal de navegación:
 * - Si no hay sesión activa, muestra "auth" (Login / Registro).
 * - Si hay usuario autenticado, alterna entre "home" (notas) y "about".
 */
@Composable
fun AppNavigator() {
    val auth = remember { FirebaseAuth.getInstance() }
    var currentUserEmail by remember { mutableStateOf(auth.currentUser?.email) }
    var currentScreen by remember {
        mutableStateOf(if (auth.currentUser != null) "home" else "auth")
    }

    when (currentScreen) {
        "auth" -> AuthScreen(
            onAuthSuccess = {
                currentUserEmail = auth.currentUser?.email
                currentScreen = "home"
            }
        )
        "home" -> NoteKeeperScreen(
            userEmail = currentUserEmail ?: "",
            onNavigateToAbout = { currentScreen = "about" },
            onSignOut = {
                auth.signOut()
                currentUserEmail = null
                currentScreen = "auth"
            }
        )
        "about" -> AboutScreen(
            onNavigateBack = { currentScreen = "home" }
        )
    }
}

/**
 * Pantalla de inicio de sesión y registro con Firebase Authentication (Email / Password).
 */
@Composable
fun AuthScreen(onAuthSuccess: () -> Unit) {
    val auth = remember { FirebaseAuth.getInstance() }

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isRegisterMode by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Note Keeper Cloud",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = if (isRegisterMode) {
                "Create a new account to sync notes to Firestore"
            } else {
                "Sign in to access your cloud notes"
            },
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(20.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password (min. 6 characters)") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = {
                val cleanEmail = email.trim()
                val cleanPassword = password.trim()

                if (cleanEmail.isEmpty() || cleanPassword.length < 6) {
                    errorMessage = "Enter a valid email and a password of at least 6 characters."
                    return@Button
                }

                isLoading = true
                errorMessage = ""

                val task = if (isRegisterMode) {
                    auth.createUserWithEmailAndPassword(cleanEmail, cleanPassword)
                } else {
                    auth.signInWithEmailAndPassword(cleanEmail, cleanPassword)
                }

                task.addOnCompleteListener { result ->
                    isLoading = false
                    if (result.isSuccessful) {
                        onAuthSuccess()
                    } else {
                        errorMessage = result.exception?.localizedMessage ?: "Authentication failed."
                    }
                }
            },
            enabled = !isLoading,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp
                )
            } else {
                Text(if (isRegisterMode) "Create Account" else "Sign In")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        TextButton(
            onClick = {
                isRegisterMode = !isRegisterMode
                errorMessage = ""
            },
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Text(
                if (isRegisterMode) {
                    "Already have an account? Sign In"
                } else {
                    "Need an account? Register here"
                }
            )
        }

        if (errorMessage.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = errorMessage,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

/**
 * Función auxiliar para obtener la colección de notas del usuario autenticado:
 * users/{uid}/notes
 */
private fun userNotesCollection(db: FirebaseFirestore, uid: String) =
    db.collection("users").document(uid).collection("notes")

/**
 * Carga las notas del usuario actual desde Cloud Firestore.
 */
private fun fetchNotesFromFirestore(
    db: FirebaseFirestore,
    uid: String,
    onResult: (List<NoteModel>, String?) -> Unit
) {
    userNotesCollection(db, uid)
        .get()
        .addOnSuccessListener { snapshot ->
            val loaded = snapshot.documents.mapNotNull { doc ->
                val title = doc.getString("title") ?: return@mapNotNull null
                val content = doc.getString("content") ?: ""
                NoteModel(
                    id = doc.id,
                    title = title,
                    content = content
                )
            }
            onResult(loaded, null)
        }
        .addOnFailureListener { exception ->
            onResult(emptyList(), exception.localizedMessage ?: "Error loading notes.")
        }
}

/**
 * Pantalla principal de gestión de notas conectada a Cloud Firestore.
 */
@Composable
fun NoteKeeperScreen(
    userEmail: String,
    onNavigateToAbout: () -> Unit,
    onSignOut: () -> Unit
) {
    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseFirestore.getInstance() }
    val uid = auth.currentUser?.uid

    var titleInput by remember { mutableStateOf("") }
    var contentInput by remember { mutableStateOf("") }
    var notesList by remember { mutableStateOf(listOf<NoteModel>()) }
    var isListVisible by remember { mutableStateOf(false) }

    // Guarda el ID de la nota en edición ("" si es una nota nueva)
    var editingNoteId by remember { mutableStateOf("") }

    // Nota pendiente de confirmación para borrar
    var noteToDelete by remember { mutableStateOf<NoteModel?>(null) }

    var statusMessage by remember { mutableStateOf("") }

    // Diálogo modal de confirmación antes de eliminar en Firestore
    noteToDelete?.let { targetNote ->
        AlertDialog(
            onDismissRequest = { noteToDelete = null },
            title = { Text(text = "Delete Note") },
            text = {
                Text(
                    text = "Are you sure you want to delete '${targetNote.title}'? This action cannot be undone."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (uid != null && targetNote.id.isNotEmpty()) {
                            userNotesCollection(db, uid).document(targetNote.id)
                                .delete()
                                .addOnSuccessListener {
                                    notesList = notesList.filterNot { it.id == targetNote.id }
                                    if (editingNoteId == targetNote.id) {
                                        editingNoteId = ""
                                        titleInput = ""
                                        contentInput = ""
                                    }
                                    statusMessage = "Note deleted from cloud."
                                }
                                .addOnFailureListener { e ->
                                    statusMessage = "Delete failed: ${e.localizedMessage}"
                                }
                        }
                        noteToDelete = null
                    }
                ) {
                    Text(
                        text = "Delete",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        noteToDelete = null
                        statusMessage = "Deletion cancelled."
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Note Keeper App",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (userEmail.isNotEmpty()) "Signed in: $userEmail" else "Cloud Sync Active",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            TextButton(onClick = onSignOut) {
                Text("Sign Out")
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = if (editingNoteId.isEmpty()) {
                "Create a new note below"
            } else {
                "Editing note: '$titleInput'"
            },
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = titleInput,
            onValueChange = { titleInput = it },
            label = { Text("Note Title") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = contentInput,
            onValueChange = { contentInput = it },
            label = { Text("Note Content") },
            modifier = Modifier
                .fillMaxWidth()
                .height(100.dp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    val trimmedTitle = titleInput.trim()
                    val trimmedContent = contentInput.trim()

                    if (uid == null) {
                        statusMessage = "User session not found. Please sign in again."
                        return@Button
                    }

                    if (trimmedTitle.isEmpty() || trimmedContent.isEmpty()) {
                        statusMessage = "Please fill both title and content."
                        return@Button
                    }

                    val notesRef = userNotesCollection(db, uid)

                    if (editingNoteId.isEmpty()) {
                        val newDocRef = notesRef.document()
                        val noteData = mapOf(
                            "title" to trimmedTitle,
                            "content" to trimmedContent
                        )
                        newDocRef.set(noteData)
                            .addOnSuccessListener {
                                val createdNote = NoteModel(
                                    id = newDocRef.id,
                                    title = trimmedTitle,
                                    content = trimmedContent
                                )
                                titleInput = ""
                                contentInput = ""
                                statusMessage = "Note saved to Firestore!"
                                if (isListVisible) {
                                    notesList = notesList + createdNote
                                }
                            }
                            .addOnFailureListener { e ->
                                statusMessage = "Save failed: ${e.localizedMessage}"
                            }
                    } else {
                        val docId = editingNoteId
                        val updatedData = mapOf(
                            "title" to trimmedTitle,
                            "content" to trimmedContent
                        )
                        notesRef.document(docId)
                            .set(updatedData)
                            .addOnSuccessListener {
                                val updatedNote = NoteModel(
                                    id = docId,
                                    title = trimmedTitle,
                                    content = trimmedContent
                                )
                                editingNoteId = ""
                                titleInput = ""
                                contentInput = ""
                                statusMessage = "Note updated in Firestore!"
                                if (isListVisible) {
                                    notesList = notesList.map {
                                        if (it.id == docId) updatedNote else it
                                    }
                                }
                            }
                            .addOnFailureListener { e ->
                                statusMessage = "Update failed: ${e.localizedMessage}"
                            }
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                Text(if (editingNoteId.isEmpty()) "Save Note" else "Update Note")
            }

            Button(
                onClick = {
                    if (uid == null) {
                        statusMessage = "User session not found."
                        return@Button
                    }
                    fetchNotesFromFirestore(db, uid) { loadedNotes, error ->
                        isListVisible = true
                        if (error != null) {
                            statusMessage = error
                        } else {
                            notesList = loadedNotes
                            statusMessage = if (loadedNotes.isEmpty()) {
                                "No cloud notes found."
                            } else {
                                "Loaded ${loadedNotes.size} note(s) from cloud."
                            }
                        }
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("Load Notes")
            }
        }

        if (editingNoteId.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            TextButton(
                onClick = {
                    editingNoteId = ""
                    titleInput = ""
                    contentInput = ""
                    statusMessage = "Edit cancelled."
                },
                modifier = Modifier.align(Alignment.End)
            ) {
                Text("Cancel Edit")
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (statusMessage.isNotEmpty()) {
            Text(
                text = statusMessage,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider()
        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Saved Notes List",
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (!isListVisible) {
            Text(
                text = "Press 'Load Notes' to view your cloud notes here.",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
        } else if (notesList.isEmpty()) {
            Text(
                text = "Your cloud notes list is currently empty.",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(items = notesList, key = { it.id }) { noteItem ->
                    NoteItemCard(
                        note = noteItem,
                        onEditClick = {
                            titleInput = noteItem.title
                            contentInput = noteItem.content
                            editingNoteId = noteItem.id
                            statusMessage = "Editing '${noteItem.title}'..."
                        },
                        onDeleteClick = {
                            noteToDelete = noteItem
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        TextButton(
            onClick = onNavigateToAbout,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Text("About this App")
        }
    }
}

/**
 * Tarjeta visual de una nota con su título personalizado, contenido y acciones.
 */
@Composable
fun NoteItemCard(
    note: NoteModel,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Text(
                text = note.title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = note.content,
                fontSize = 14.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                OutlinedButton(
                    onClick = onEditClick,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text("Edit", fontSize = 13.sp)
                }

                Spacer(modifier = Modifier.width(8.dp))

                OutlinedButton(
                    onClick = onDeleteClick,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Delete",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

/**
 * Segunda pantalla de la aplicación (About).
 */
@Composable
fun AboutScreen(onNavigateBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "About Note Keeper",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Note Keeper App is a multi-screen Android application built with Kotlin and Jetpack Compose with Firebase Authentication and Cloud Firestore.",
            fontSize = 16.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Key Features:\n" +
                    "• User sign in and registration with Firebase Authentication.\n" +
                    "• Create, view, edit, and delete notes with custom titles in Cloud Firestore.\n" +
                    "• Interactive delete confirmation dialogs.\n" +
                    "• Multi-screen navigation architecture.",
            fontSize = 15.sp
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Developed by Esteban Spitale",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.secondary
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onNavigateBack,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Back to Notes")
        }
    }
}