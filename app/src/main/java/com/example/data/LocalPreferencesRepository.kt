package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.SavedProtectedOrder
import com.example.model.StudentProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "conecteam_school_prefs")

class LocalPreferencesRepository(private val context: Context) {

    private object Keys {
        val STUDENT_NAME = stringPreferencesKey("student_name")
        val STUDENT_WHATSAPP = stringPreferencesKey("student_whatsapp")
        val STUDENT_EMAIL = stringPreferencesKey("student_email")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val CUSTOM_PUBLIC_KEY_PEM = stringPreferencesKey("custom_public_key_pem")
        val SAVED_ORDERS_JSON = stringPreferencesKey("saved_orders_json")
        val OPENING_SOUND_ENABLED = booleanPreferencesKey("opening_sound_enabled")
        val CUSTOM_SOUND_URI = stringPreferencesKey("custom_sound_uri")
        val CUSTOM_SOUND_NAME = stringPreferencesKey("custom_sound_name")
    }

    val studentProfileFlow: Flow<StudentProfile?> = context.dataStore.data.map { prefs ->
        val name = prefs[Keys.STUDENT_NAME].orEmpty()
        val whatsapp = prefs[Keys.STUDENT_WHATSAPP].orEmpty()
        if (name.isBlank() || whatsapp.isBlank()) {
            null
        } else {
            StudentProfile(
                fullName = name,
                whatsappNumber = whatsapp,
                email = prefs[Keys.STUDENT_EMAIL].orEmpty()
            )
        }
    }

    val isDarkThemeFlow: Flow<Boolean?> = context.dataStore.data.map { prefs ->
        prefs[Keys.DARK_THEME]
    }

    val customPublicKeyFlow: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[Keys.CUSTOM_PUBLIC_KEY_PEM]
    }

    val savedOrdersFlow: Flow<List<SavedProtectedOrder>> = context.dataStore.data.map { prefs ->
        parseSavedOrders(prefs[Keys.SAVED_ORDERS_JSON].orEmpty())
    }

    val openingSoundEnabledFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.OPENING_SOUND_ENABLED] ?: true
    }

    val customSoundFlow: Flow<Pair<String?, String?>> = context.dataStore.data.map { prefs ->
        prefs[Keys.CUSTOM_SOUND_URI] to prefs[Keys.CUSTOM_SOUND_NAME]
    }

    suspend fun saveStudentProfile(profile: StudentProfile) {
        context.dataStore.edit { prefs ->
            prefs[Keys.STUDENT_NAME] = profile.fullName.trim()
            prefs[Keys.STUDENT_WHATSAPP] = profile.whatsappNumber.trim()
            prefs[Keys.STUDENT_EMAIL] = profile.email.trim()
        }
    }

    suspend fun clearStudentProfile() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.STUDENT_NAME)
            prefs.remove(Keys.STUDENT_WHATSAPP)
            prefs.remove(Keys.STUDENT_EMAIL)
        }
    }

    suspend fun setDarkTheme(dark: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DARK_THEME] = dark
        }
    }

    suspend fun saveCustomPublicKeyPem(pem: String?) {
        context.dataStore.edit { prefs ->
            if (pem.isNullOrBlank()) {
                prefs.remove(Keys.CUSTOM_PUBLIC_KEY_PEM)
            } else {
                prefs[Keys.CUSTOM_PUBLIC_KEY_PEM] = pem.trim()
            }
        }
    }

    suspend fun setOpeningSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.OPENING_SOUND_ENABLED] = enabled
        }
    }

    suspend fun saveCustomOpeningSound(uriString: String?, displayName: String?) {
        context.dataStore.edit { prefs ->
            if (uriString.isNullOrBlank()) {
                prefs.remove(Keys.CUSTOM_SOUND_URI)
                prefs.remove(Keys.CUSTOM_SOUND_NAME)
            } else {
                prefs[Keys.CUSTOM_SOUND_URI] = uriString
                prefs[Keys.CUSTOM_SOUND_NAME] = displayName ?: "Áudio personalizado"
            }
        }
    }

    suspend fun saveProtectedOrderFile(
        orderNumber: String,
        title: String,
        subject: String,
        schoolClassLabel: String,
        totalPages: Int,
        priceKz: Int,
        orderCodeToken: String,
        protectedFileContent: String,
        fileName: String
    ): SavedProtectedOrder {
        val dir = File(context.filesDir, "protected_orders").apply { mkdirs() }
        val file = File(dir, fileName)
        file.writeText(protectedFileContent, Charsets.UTF_8)

        val record = SavedProtectedOrder(
            orderNumber = orderNumber,
            title = title,
            subject = subject,
            schoolClassLabel = schoolClassLabel,
            totalPages = totalPages,
            priceKz = priceKz,
            orderCodeToken = orderCodeToken,
            protectedFilePath = file.absolutePath,
            createdAtMillis = System.currentTimeMillis()
        )

        context.dataStore.edit { prefs ->
            val current = parseSavedOrders(prefs[Keys.SAVED_ORDERS_JSON].orEmpty()).toMutableList()
            current.removeAll { it.orderNumber == orderNumber }
            current.add(0, record)
            prefs[Keys.SAVED_ORDERS_JSON] = serializeSavedOrders(current.take(20))
        }
        return record
    }

    private fun parseSavedOrders(json: String): List<SavedProtectedOrder> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(json)
            (0 until array.length()).map { idx ->
                val obj = array.getJSONObject(idx)
                SavedProtectedOrder(
                    orderNumber = obj.getString("orderNumber"),
                    title = obj.getString("title"),
                    subject = obj.getString("subject"),
                    schoolClassLabel = obj.getString("schoolClassLabel"),
                    totalPages = obj.getInt("totalPages"),
                    priceKz = obj.getInt("priceKz"),
                    orderCodeToken = obj.getString("orderCodeToken"),
                    protectedFilePath = obj.getString("protectedFilePath"),
                    createdAtMillis = obj.getLong("createdAtMillis")
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeSavedOrders(list: List<SavedProtectedOrder>): String {
        val array = JSONArray()
        list.forEach { item ->
            array.put(JSONObject().apply {
                put("orderNumber", item.orderNumber)
                put("title", item.title)
                put("subject", item.subject)
                put("schoolClassLabel", item.schoolClassLabel)
                put("totalPages", item.totalPages)
                put("priceKz", item.priceKz)
                put("orderCodeToken", item.orderCodeToken)
                put("protectedFilePath", item.protectedFilePath)
                put("createdAtMillis", item.createdAtMillis)
            })
        }
        return array.toString()
    }
}
