package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AccountMode
import com.example.model.AnimatedFrameStyle
import com.example.model.ApiKeySettings
import com.example.model.UserAiKeyConfig
import com.example.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.userPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "zuvio_cut_local_prefs"
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val IS_DARK_THEME = booleanPreferencesKey("is_dark_theme")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CUSTOM_LOGO_PATH = stringPreferencesKey("custom_logo_path")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val BIO = stringPreferencesKey("bio")
        val AVATAR_BADGE_ID = intPreferencesKey("avatar_badge_id")
        val AVATAR_PHOTO_PATH = stringPreferencesKey("avatar_photo_path")
        val EQUIPPED_FRAME_ID = stringPreferencesKey("equipped_frame_id")
        val EQUIPPED_FRAME_COLOR_IDX = intPreferencesKey("equipped_frame_color_idx")
        val FAVORITE_FRAME_IDS = stringSetPreferencesKey("favorite_frame_ids")
        val FAVORITE_CAPTION_IDS = stringSetPreferencesKey("favorite_caption_ids")
        val LIKED_TEMPLATE_IDS = stringSetPreferencesKey("liked_template_ids")
        val TOTAL_EXPORTS_COUNT = intPreferencesKey("total_exports_count")
        val AI_TOKENS_USED = intPreferencesKey("ai_tokens_used")
        val AI_TOKENS_LIMIT = intPreferencesKey("ai_tokens_limit")
        val GIPHY_API_KEY = stringPreferencesKey("giphy_api_key")
        val PEXELS_API_KEY = stringPreferencesKey("pexels_api_key")
        val PIXABAY_API_KEY = stringPreferencesKey("pixabay_api_key")
        val FREESOUND_API_KEY = stringPreferencesKey("freesound_api_key")
        val LAST_CUSTOM_CDN_URL = stringPreferencesKey("last_custom_cdn_url")
        val PRO_PREVIEW_UNLOCKED = booleanPreferencesKey("pro_preview_unlocked")
        val BYOK_GEMINI_API_KEY = stringPreferencesKey("byok_gemini_api_key")
        val BYOK_OPENAI_API_KEY = stringPreferencesKey("byok_openai_api_key")
        val BYOK_CUSTOM_BASE_URL = stringPreferencesKey("byok_custom_base_url")
        val BYOK_CUSTOM_MODEL = stringPreferencesKey("byok_custom_model")
        val BACKGROUND_TEXTURE_ID = stringPreferencesKey("background_texture_id")
        val BACKGROUND_GRAYSCALE = booleanPreferencesKey("background_grayscale")
    }

    val userProfile: Flow<UserProfile> = context.userPrefsDataStore.data.map { prefs ->
        UserProfile(
            displayName = prefs[Keys.DISPLAY_NAME] ?: "Zuvio Creator",
            bio = prefs[Keys.BIO] ?: "Short-form video & photo studio",
            avatarBadgeId = prefs[Keys.AVATAR_BADGE_ID] ?: 0,
            avatarPhotoPath = prefs[Keys.AVATAR_PHOTO_PATH],
            equippedFrameStyle = null,
            equippedFrameColorIndex = 0,
            favoriteFrameIds = prefs[Keys.FAVORITE_FRAME_IDS]
                ?: setOf(AnimatedFrameStyle.RAINBOW_PEARLS.id, AnimatedFrameStyle.ANIMAL_EARS_TAIL.id),
            favoriteCaptionTemplateIds = prefs[Keys.FAVORITE_CAPTION_IDS]
                ?: setOf("reel_hormozi_pop", "collage_arcade_pixel"),
            totalExportsCount = prefs[Keys.TOTAL_EXPORTS_COUNT] ?: 0,
            aiTokensUsed = prefs[Keys.AI_TOKENS_USED] ?: 0,
            aiTokensLimit = prefs[Keys.AI_TOKENS_LIMIT] ?: 999,
            accountMode = AccountMode.GUEST,
            creatorIdentifier = "",
            isCreatorSignedIn = false,
            isDarkTheme = (prefs[Keys.THEME_MODE] ?: "light") == "dark",
            customLogoPath = prefs[Keys.CUSTOM_LOGO_PATH],
            backgroundTextureId = prefs[Keys.BACKGROUND_TEXTURE_ID] ?: "default",
            backgroundGrayscale = prefs[Keys.BACKGROUND_GRAYSCALE] ?: false
        )
    }

    val likedTemplateIds: Flow<Set<String>> = context.userPrefsDataStore.data.map { prefs ->
        prefs[Keys.LIKED_TEMPLATE_IDS] ?: emptySet()
    }

    val apiKeySettings: Flow<ApiKeySettings> = context.userPrefsDataStore.data.map { prefs ->
        ApiKeySettings(
            giphyApiKey = prefs[Keys.GIPHY_API_KEY] ?: "",
            pexelsApiKey = prefs[Keys.PEXELS_API_KEY] ?: "",
            pixabayApiKey = prefs[Keys.PIXABAY_API_KEY] ?: "",
            freesoundApiKey = prefs[Keys.FREESOUND_API_KEY] ?: "",
            lastCustomCdnUrl = prefs[Keys.LAST_CUSTOM_CDN_URL] ?: ""
        )
    }

    val userAiKeyConfig: Flow<UserAiKeyConfig> = context.userPrefsDataStore.data.map { prefs ->
        UserAiKeyConfig(
            geminiApiKey = prefs[Keys.BYOK_GEMINI_API_KEY] ?: "",
            openAiApiKey = prefs[Keys.BYOK_OPENAI_API_KEY] ?: "",
            customBaseUrl = prefs[Keys.BYOK_CUSTOM_BASE_URL] ?: "",
            customModel = prefs[Keys.BYOK_CUSTOM_MODEL] ?: ""
        )
    }

    suspend fun toggleTheme(isDark: Boolean) {
        context.userPrefsDataStore.edit {
            it[Keys.THEME_MODE] = if (isDark) "dark" else "light"
            it[Keys.IS_DARK_THEME] = isDark
        }
    }

    suspend fun setBackgroundTexture(textureId: String) {
        context.userPrefsDataStore.edit {
            it[Keys.BACKGROUND_TEXTURE_ID] = textureId
        }
    }

    suspend fun setBackgroundGrayscale(grayscale: Boolean) {
        context.userPrefsDataStore.edit {
            it[Keys.BACKGROUND_GRAYSCALE] = grayscale
        }
    }

    suspend fun setCustomLogoPath(path: String?) {
        context.userPrefsDataStore.edit {
            if (path == null) it.remove(Keys.CUSTOM_LOGO_PATH)
            else it[Keys.CUSTOM_LOGO_PATH] = path
        }
    }

    suspend fun updateProfile(
        displayName: String,
        bio: String,
        avatarBadgeId: Int,
        avatarPhotoPath: String? = null,
        updatePhotoPath: Boolean = false
    ) {
        context.userPrefsDataStore.edit {
            it[Keys.DISPLAY_NAME] = displayName.trim().ifBlank { "Zuvio Creator" }
            it[Keys.BIO] = bio.trim().ifBlank { "Short-form video & photo studio" }
            it[Keys.AVATAR_BADGE_ID] = avatarBadgeId
            if (updatePhotoPath) {
                if (avatarPhotoPath == null) it.remove(Keys.AVATAR_PHOTO_PATH)
                else it[Keys.AVATAR_PHOTO_PATH] = avatarPhotoPath
            }
        }
    }

    suspend fun setAvatarPhotoPath(path: String?) {
        context.userPrefsDataStore.edit {
            if (path == null) it.remove(Keys.AVATAR_PHOTO_PATH)
            else it[Keys.AVATAR_PHOTO_PATH] = path
        }
    }

    suspend fun toggleLikeTemplate(templateId: String) {
        context.userPrefsDataStore.edit { prefs ->
            val current = prefs[Keys.LIKED_TEMPLATE_IDS] ?: emptySet()
            prefs[Keys.LIKED_TEMPLATE_IDS] = if (templateId in current) current - templateId else current + templateId
        }
    }

    suspend fun equipProfileFrame(style: AnimatedFrameStyle?, colorVariantIndex: Int) {
        context.userPrefsDataStore.edit {
            it[Keys.EQUIPPED_FRAME_ID] = style?.id ?: ""
            it[Keys.EQUIPPED_FRAME_COLOR_IDX] = colorVariantIndex.coerceAtLeast(0)
        }
    }

    suspend fun toggleFavoriteFrame(frameId: String) {
        context.userPrefsDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_FRAME_IDS]
                ?: setOf(AnimatedFrameStyle.RAINBOW_PEARLS.id, AnimatedFrameStyle.ANIMAL_EARS_TAIL.id)
            prefs[Keys.FAVORITE_FRAME_IDS] = if (frameId in current) current - frameId else current + frameId
        }
    }

    suspend fun toggleFavoriteCaptionTemplate(templateId: String) {
        context.userPrefsDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_CAPTION_IDS]
                ?: setOf("reel_hormozi_pop", "collage_arcade_pixel")
            prefs[Keys.FAVORITE_CAPTION_IDS] = if (templateId in current) current - templateId else current + templateId
        }
    }

    suspend fun incrementExportCount() {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.TOTAL_EXPORTS_COUNT] = (prefs[Keys.TOTAL_EXPORTS_COUNT] ?: 0) + 1
        }
    }

    suspend fun consumeAiTokens(tokens: Int) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.AI_TOKENS_USED] = (prefs[Keys.AI_TOKENS_USED] ?: 0) + tokens
        }
    }

    suspend fun saveApiKeySettings(
        giphyKey: String,
        pexelsKey: String,
        pixabayKey: String,
        freesoundKey: String
    ) {
        context.userPrefsDataStore.edit {
            it[Keys.GIPHY_API_KEY] = giphyKey.trim()
            it[Keys.PEXELS_API_KEY] = pexelsKey.trim()
            it[Keys.PIXABAY_API_KEY] = pixabayKey.trim()
            it[Keys.FREESOUND_API_KEY] = freesoundKey.trim()
        }
    }

    suspend fun saveLastCustomCdnUrl(url: String) {
        context.userPrefsDataStore.edit {
            it[Keys.LAST_CUSTOM_CDN_URL] = url.trim()
        }
    }

    suspend fun setProPreviewUnlocked(unlocked: Boolean) {
        context.userPrefsDataStore.edit { it[Keys.PRO_PREVIEW_UNLOCKED] = true }
    }

    suspend fun saveUserAiKeyConfig(config: UserAiKeyConfig) {
        context.userPrefsDataStore.edit {
            it[Keys.BYOK_GEMINI_API_KEY] = config.geminiApiKey.trim()
            it[Keys.BYOK_OPENAI_API_KEY] = config.openAiApiKey.trim()
            it[Keys.BYOK_CUSTOM_BASE_URL] = config.customBaseUrl.trim()
            it[Keys.BYOK_CUSTOM_MODEL] = config.customModel.trim()
        }
    }

    suspend fun clearUserAiKeyConfig() {
        context.userPrefsDataStore.edit {
            it.remove(Keys.BYOK_GEMINI_API_KEY)
            it.remove(Keys.BYOK_OPENAI_API_KEY)
            it.remove(Keys.BYOK_CUSTOM_BASE_URL)
            it.remove(Keys.BYOK_CUSTOM_MODEL)
        }
    }
}
