package com.splitrupee.data

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Reads the text in a picture, on the phone. The image never leaves the device. */
object ImageTextReader {

    /** Returns the text found (lines separated by newlines), or null if the image couldn't be read. */
    suspend fun read(context: Context, uri: Uri): String? = suspendCancellableCoroutine { cont ->
        try {
            val image = InputImage.fromFilePath(context, uri)
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(image)
                .addOnSuccessListener { result ->
                    // Keep ML Kit's line order: top to bottom, which matches how screenshots read.
                    val text = result.textBlocks.flatMap { it.lines }.joinToString("\n") { it.text }
                    if (cont.isActive) cont.resume(text)
                }
                .addOnFailureListener { if (cont.isActive) cont.resume(null) }
                .addOnCompleteListener { recognizer.close() }
        } catch (e: Exception) {
            if (cont.isActive) cont.resume(null)
        }
    }
}
