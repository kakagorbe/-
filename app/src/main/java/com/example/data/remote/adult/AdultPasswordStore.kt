package com.example.data.remote.adult

import java.security.MessageDigest

/**
 * Adults-section password check (1.0.21).
 *
 * ONE fixed password for everyone who has the app — the user creates
 * no password of their own any more. Only the salted SHA-256 hash of
 * that password lives in the code (salt + password, UTF-8, hex
 * lowercase); the password itself is never stored anywhere — not in
 * code, not on the device, not in any DataStore. There is no
 * create/forgot flow any more: whoever does not know the password is
 * sent to the maker on Telegram (see the dialog).
 *
 * Known limitation: the repo is public, so the hash below is visible
 * to anyone reading the code. This gate keeps casual users out; it is
 * not real security — anyone who can read the hash can brute-force a
 * short password offline.
 *
 * Verification is constant-time ([MessageDigest.isEqual]).
 */
class AdultPasswordStore {

  /** True when [password] is the fixed adults password. */
  fun verify(password: String): Boolean {
    val actualHex = hashPasswordHex(password)
    return MessageDigest.isEqual(
      actualHex.toByteArray(Charsets.UTF_8),
      EXPECTED_HASH_HEX.toByteArray(Charsets.UTF_8),
    )
  }

  private fun hashPasswordHex(password: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val bytes = digest.digest((SALT + password).toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it.toInt() and 0xFF) }
  }

  companion object {
    /** Salt prefix for the fixed-password hash (hex string, public). */
    private const val SALT = "60b0ad7ce64ee1fc17ca7cfba098032c"

    /** SHA-256 hex of (SALT + fixed password), UTF-8, lowercase. */
    private const val EXPECTED_HASH_HEX =
      "0a9459633d23e93e943d05af4c4b7324d2ea303dd0c2e308bc1f9aa655c338bb"
  }
}
