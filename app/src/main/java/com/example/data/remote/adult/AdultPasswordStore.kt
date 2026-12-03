package com.example.data.remote.adult

import android.content.Context
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.security.MessageDigest
import java.security.SecureRandom
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first

/**
 * Adults-section password store (1.0.17).
 *
 * Dedicated DataStore preferences file ("adult_password"), separate from
 * the settings DataStore. Stores ONLY a random salt (Base64, 16 bytes)
 * and a hash (Base64, SHA-256 of salt bytes || password UTF-8 bytes).
 * The password itself is never stored in any form, and there is no
 * hardcoded password anywhere. Verification is constant-time.
 *
 * A corrupt or unreadable store behaves as "no password set".
 */
private val Context.adultPasswordDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "adult_password")

class AdultPasswordStore(
  private val context: Context,
) {
  private object Keys {
    val SALT = stringPreferencesKey("salt")
    val HASH = stringPreferencesKey("hash")
  }

  suspend fun hasPassword(): Boolean {
    return try {
      val prefs = readPrefs()
      !prefs[Keys.SALT].isNullOrBlank() && !prefs[Keys.HASH].isNullOrBlank()
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      false
    }
  }

  suspend fun verify(password: String): Boolean {
    return try {
      val prefs = readPrefs()
      val saltBase64 = prefs[Keys.SALT] ?: return false
      val hashBase64 = prefs[Keys.HASH] ?: return false
      val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
      val expected = Base64.decode(hashBase64, Base64.NO_WRAP)
      val actual = hashPassword(salt, password)
      MessageDigest.isEqual(expected, actual)
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      false
    }
  }

  /** Sets (or replaces) the password, generating a fresh random salt. */
  suspend fun setPassword(password: String) {
    try {
      val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
      val hash = hashPassword(salt, password)
      context.adultPasswordDataStore.edit { prefs ->
        prefs[Keys.SALT] = Base64.encodeToString(salt, Base64.NO_WRAP)
        prefs[Keys.HASH] = Base64.encodeToString(hash, Base64.NO_WRAP)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      // Best effort: verify() reports whether a password ended up stored.
    }
  }

  suspend fun clearPassword() {
    try {
      context.adultPasswordDataStore.edit { prefs ->
        prefs.remove(Keys.SALT)
        prefs.remove(Keys.HASH)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      // Best effort: hasPassword() reports whether anything remains.
    }
  }

  private suspend fun readPrefs(): Preferences {
    return try {
      context.adultPasswordDataStore.data
        .catch { emit(emptyPreferences()) }
        .first()
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      emptyPreferences()
    }
  }

  private fun hashPassword(salt: ByteArray, password: String): ByteArray {
    val digest = MessageDigest.getInstance("SHA-256")
    digest.update(salt)
    digest.update(password.toByteArray(Charsets.UTF_8))
    return digest.digest()
  }
}
