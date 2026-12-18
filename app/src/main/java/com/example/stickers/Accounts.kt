package com.example.stickers

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

data class User(val id: String, val email: String, val name: String, val salt: String, val hash: String)

/** Accounts live only on this phone. Passwords are stored as salted SHA-256 hashes. */
object Accounts {
    private const val SESSION = "session"

    private fun prefs(c: Context) = c.getSharedPreferences("restwicker", Context.MODE_PRIVATE)

    fun userDir(c: Context, id: String) = File(c.filesDir, "users/$id").apply { mkdirs() }
    fun pfpFile(c: Context, id: String) = File(userDir(c, id), "pfp.jpg")
    fun bannerFile(c: Context, id: String) = File(userDir(c, id), "banner.jpg")

    /** The signed-in user's id, or "guest" when nobody is signed in. */
    fun currentId(c: Context): String = prefs(c).getString(SESSION, null) ?: "guest"

    fun current(c: Context): User? {
        val id = prefs(c).getString(SESSION, null) ?: return null
        if (id == "guest") return User("guest", "", "Guest", "", "")
        return all(c).find { it.id == id }
    }

    /** Skips sign-in; packs are kept in a local guest space. */
    fun continueAsGuest(c: Context) {
        prefs(c).edit().putString(SESSION, "guest").apply()
    }

    private fun all(c: Context): List<User> {
        val f = File(c.filesDir, "accounts.json")
        if (!f.exists()) return emptyList()
        val arr = JSONArray(f.readText())
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            User(o.getString("id"), o.getString("email"), o.getString("name"),
                o.getString("salt"), o.getString("hash"))
        }
    }

    private fun saveAll(c: Context, users: List<User>) {
        val arr = JSONArray()
        users.forEach { u ->
            arr.put(JSONObject().put("id", u.id).put("email", u.email).put("name", u.name)
                .put("salt", u.salt).put("hash", u.hash))
        }
        File(c.filesDir, "accounts.json").writeText(arr.toString())
    }

    private fun hash(password: String, salt: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest((salt + password).toByteArray())
            .joinToString("") { "%02x".format(it) }

    /** Returns an error message, or null when the account was created and signed in. */
    fun register(c: Context, email: String, name: String, password: String): String? {
        val e = email.trim().lowercase()
        if (!e.contains("@") || !e.contains(".")) return "Enter a valid email"
        if (name.isBlank()) return "Enter your name"
        if (password.length < 6) return "Password needs at least 6 characters"
        val users = all(c)
        if (users.any { it.email == e }) return "An account with this email already exists"
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
            .joinToString("") { "%02x".format(it) }
        val user = User(UUID.randomUUID().toString(), e, name.trim(), salt, hash(password, salt))
        if (users.isEmpty()) {
            // Packs made before accounts existed go to the first account.
            File(c.filesDir, "packs").takeIf { it.exists() }
                ?.renameTo(File(userDir(c, user.id), "packs"))
        }
        saveAll(c, users + user)
        prefs(c).edit().putString(SESSION, user.id).apply()
        return null
    }

    /** Returns an error message, or null when signed in. */
    fun signIn(c: Context, email: String, password: String): String? {
        val u = all(c).find { it.email == email.trim().lowercase() } ?: return "No account with that email"
        if (hash(password, u.salt) != u.hash) return "Wrong password"
        prefs(c).edit().putString(SESSION, u.id).apply()
        return null
    }

    fun signOut(c: Context) {
        prefs(c).edit().remove(SESSION).apply()
    }

    /** Saves a square profile picture, and a zoomed-in version of it as the banner. */
    fun setPfp(c: Context, id: String, src: Bitmap) {
        val s = min(src.width, src.height)
        if (s < 3) return
        val square = Bitmap.createBitmap(src, (src.width - s) / 2, (src.height - s) / 2, s, s)
        saveJpeg(Bitmap.createScaledBitmap(square, 512, 512, true), pfpFile(c, id))
        saveJpeg(zoomedBanner(square), bannerFile(c, id))
    }

    /** Saves a banner picked by the user, cropped to a 3:1 strip. */
    fun setBanner(c: Context, id: String, src: Bitmap) {
        var w = src.width
        var h = w / 3
        if (h > src.height) {
            h = src.height
            w = h * 3
        }
        val crop = Bitmap.createBitmap(src, (src.width - w) / 2, (src.height - h) / 2, w, h)
        saveJpeg(Bitmap.createScaledBitmap(crop, 1200, 400, true), bannerFile(c, id))
    }

    /** Center crop at 2x zoom, shaped as a 3:1 strip. */
    private fun zoomedBanner(square: Bitmap): Bitmap {
        val w = max(3, square.width / 2)
        val h = w / 3
        val crop = Bitmap.createBitmap(square, (square.width - w) / 2, (square.height - h) / 2, w, h)
        return Bitmap.createScaledBitmap(crop, 1200, 400, true)
    }

    private fun saveJpeg(b: Bitmap, f: File) {
        f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    }

    /** Decodes a picked photo at a size that fits comfortably in memory. */
    fun decode(c: Context, uri: Uri): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = max(1, max(bounds.outWidth, bounds.outHeight) / 1024)
        }
        return c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }
}
