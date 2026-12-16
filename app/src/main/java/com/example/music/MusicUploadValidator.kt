package com.example.music

import java.util.Locale

data class MusicUploadValidationInput(
    val title: String,
    val artistName: String,
    val albumName: String,
    val category: String,
    val description: String,
    val bpm: Int,
    val audioUri: String?,
    val audioMimeType: String?,
    val audioFileName: String?,
    val audioSizeBytes: Long,
    val artworkUri: String?,
    val artworkMimeType: String?,
    val artworkSizeBytes: Long,
    val licenseType: String,
    val isRightsConfirmed: Boolean,
    val lyrics: String = "",
)

sealed interface MusicUploadValidationResult {
    data object Valid : MusicUploadValidationResult
    data class Invalid(val reason: String) : MusicUploadValidationResult
}

object MusicUploadValidator {
    const val MAX_AUDIO_BYTES: Long = 30L * 1024L * 1024L
    const val MAX_ARTWORK_BYTES: Long = 10L * 1024L * 1024L

    val SUPPORTED_CATEGORIES = listOf(
        "Electronic",
        "Dark Ambient",
        "Minimal Techno",
        "Lo-Fi Noir",
        "Cinematic Synth",
        "Neo-Classical",
        "Hip-Hop / Beats",
        "Indie & Alt",
    )

    val SUPPORTED_LICENSES = listOf(
        "ORIGINAL" to "Creator Original",
        "PUBLIC_DOMAIN" to "Public Domain",
        "CC_LICENSED" to "Creative Commons",
    )

    private val ALLOWED_AUDIO_MIMES = setOf(
        "audio/mpeg",
        "audio/mp3",
        "audio/mp4",
        "audio/x-m4a",
        "audio/m4a",
        "audio/wav",
        "audio/x-wav",
        "audio/wave",
        "audio/ogg",
        "audio/flac",
        "audio/x-flac",
        "audio/aac",
    )

    private val ALLOWED_AUDIO_EXTENSIONS = setOf(
        "mp3", "m4a", "wav", "ogg", "flac", "aac"
    )

    private val ALLOWED_IMAGE_MIMES = setOf(
        "image/jpeg",
        "image/jpg",
        "image/png",
        "image/webp",
    )

    fun validate(input: MusicUploadValidationInput): MusicUploadValidationResult {
        val title = input.title.trim()
        if (title.length < 2 || title.length > 100) {
            return MusicUploadValidationResult.Invalid("Song title must be between 2 and 100 characters.")
        }
        val artist = input.artistName.trim()
        if (artist.isEmpty() || artist.length > 80) {
            return MusicUploadValidationResult.Invalid("Artist name is required (max 80 characters).")
        }
        val album = input.albumName.trim()
        if (album.length > 80) {
            return MusicUploadValidationResult.Invalid("Album name must be 80 characters or fewer.")
        }
        val category = input.category.trim()
        if (category.length < 2 || category.length > 40) {
            return MusicUploadValidationResult.Invalid("Select a valid music category.")
        }
        if (input.description.trim().length > 500) {
            return MusicUploadValidationResult.Invalid("Music description must be 500 characters or fewer.")
        }
        if (input.lyrics.trim().length > 4000) {
            return MusicUploadValidationResult.Invalid("Authorized lyrics must be 4000 characters or fewer.")
        }
        if (input.bpm !in 40..240) {
            return MusicUploadValidationResult.Invalid("BPM must be between 40 and 240.")
        }
        if (!input.isRightsConfirmed) {
            return MusicUploadValidationResult.Invalid("Confirm that this audio is original, public-domain, or properly licensed before uploading.")
        }
        if (input.licenseType !in setOf("ORIGINAL", "PUBLIC_DOMAIN", "CC_LICENSED")) {
            return MusicUploadValidationResult.Invalid("Select a valid license declaration.")
        }

        val uri = input.audioUri?.trim().orEmpty()
        if (uri.isEmpty()) {
            return MusicUploadValidationResult.Invalid("Select an audio file (.mp3, .m4a, .wav, .ogg, .flac, or .aac).")
        }

        val mime = input.audioMimeType?.lowercase(Locale.US)?.trim()
        val ext = input.audioFileName
            ?.substringAfterLast('.', "")
            ?.lowercase(Locale.US)
            ?.trim()
            .orEmpty()

        val mimeOk = mime != null && mime in ALLOWED_AUDIO_MIMES
        val extOk = ext in ALLOWED_AUDIO_EXTENSIONS
        if (!mimeOk && !extOk) {
            return MusicUploadValidationResult.Invalid("Unsupported audio format. Use MP3, M4A, WAV, OGG, FLAC, or AAC.")
        }

        if (input.audioSizeBytes == 0L) {
            return MusicUploadValidationResult.Invalid("Selected audio file appears to be empty.")
        }
        if (input.audioSizeBytes > MAX_AUDIO_BYTES) {
            return MusicUploadValidationResult.Invalid("Audio file exceeds the 30 MB limit.")
        }

        if (!input.artworkUri.isNullOrBlank()) {
            val artMime = input.artworkMimeType?.lowercase(Locale.US)?.trim()
            if (artMime != null && artMime !in ALLOWED_IMAGE_MIMES) {
                return MusicUploadValidationResult.Invalid("Album artwork must be JPG, PNG, or WebP.")
            }
            if (input.artworkSizeBytes > MAX_ARTWORK_BYTES) {
                return MusicUploadValidationResult.Invalid("Album artwork exceeds the 10 MB limit.")
            }
        }

        return MusicUploadValidationResult.Valid
    }
}
