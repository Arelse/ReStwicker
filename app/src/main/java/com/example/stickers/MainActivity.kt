package com.example.stickers

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    companion object {
        const val REQ_PICK = 1
        const val REQ_WA = 2
    }

    private val store by lazy { PackStore(this) }
    private var pendingPackId: String? = null
    private lateinit var listBox: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!Prefs.isOnboarded(this)) {
            startActivity(Intent(this, OnboardingActivity::class.java))
            finish()
            return
        }
        if (Accounts.current(this) == null) {
            startActivity(Intent(this, AuthActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            finish()
            return
        }
        setContentView(buildUi())
        refresh()
    }

    private fun buildUi(): FrameLayout {
        val p = palette(this)
        val root = FrameLayout(this).apply { background = gradientBg(this@MainActivity) }
        floatingCircles(this, root)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(56), dp(20), dp(24))
        }
        col.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(TextView(this@MainActivity).apply {
                text = "ReStwicker"
                textSize = 30f
                setTypeface(null, Typeface.BOLD)
                setTextColor(p.text)
            }, LinearLayout.LayoutParams(0, -2, 1f))
            addView(bubble(Icon.APPEARANCE, 44).apply {
                pressable()
                setOnClickListener { startActivity(Intent(this@MainActivity, AppearanceActivity::class.java)) }
            }, LinearLayout.LayoutParams(dp(44), dp(44)).apply { setMargins(0, 0, dp(16), 0) })
            addView(bubble(Icon.PERSON, 44).apply {
                pressable()
                setOnClickListener { startActivity(Intent(this@MainActivity, AccountActivity::class.java)) }
            }, LinearLayout.LayoutParams(dp(44), dp(44)))
        })
        col.addView(pillButton("＋  New pack") { newPack() }, vlp(top = 18))

        listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(ScrollView(this).apply { addView(listBox) },
            LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(18) })

        root.addView(col, FrameLayout.LayoutParams(-1, -1))
        return root
    }

    private fun refresh() {
        listBox.removeAllViews()
        val packs = store.packs()
        if (packs.isEmpty()) {
            listBox.addView(TextView(this).apply {
                text = "No packs yet.\nTap New pack to start."
                textSize = 16f
                gravity = Gravity.CENTER
                setTextColor(palette(this@MainActivity).subtext)
                setPadding(0, dp(40), 0, 0)
            })
        }
        packs.forEachIndexed { i, pack ->
            val row = packRow(pack)
            listBox.addView(row, vlp(bottom = 12))
            row.enter(i * 60L)
        }
    }

    private fun packRow(pack: Pack): LinearLayout {
        val p = palette(this)
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = glass(this@MainActivity, 24)
            addView(bubble(Icon.STICKER, 52))
            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), 0, 0, 0)
                addView(TextView(this@MainActivity).apply {
                    text = pack.name
                    textSize = 18f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(p.text)
                })
                addView(TextView(this@MainActivity).apply {
                    text = "${pack.author} · ${pack.stickers.size}/30 stickers"
                    textSize = 14f
                    setTextColor(p.subtext)
                })
            }, LinearLayout.LayoutParams(0, -2, 1f))
            pressable()
            setOnClickListener {
                startActivity(Intent(this@MainActivity, PackActivity::class.java).putExtra("packId", pack.id))
            }
        }
    }

    private fun newPack() = showInput("New sticker pack", listOf("Pack name", "Author")) { f ->
        if (f[0].isNotEmpty() && f[1].isNotEmpty()) {
            store.create(f[0], f[1])
            refresh()
        }
    }

    private fun packMenu(pack: Pack) = showActions(pack.name, listOf(
        Act(Icon.IMAGE, "Add sticker") { pickImages(pack.id) },
        Act(Icon.CHAT, "Add to WhatsApp") { addToWhatsApp(pack) },
        Act(Icon.PENCIL, "Rename") { renamePack(pack) },
        Act(Icon.TRASH, "Delete", danger = true) { confirmDelete(pack) }
    ))

    private fun renamePack(pack: Pack) =
        showInput("Rename pack", listOf("Pack name"), listOf(pack.name)) { f ->
            if (f[0].isNotEmpty()) {
                store.rename(pack.id, f[0])
                refresh()
            }
        }

    private fun confirmDelete(pack: Pack) = showActions("Delete \"${pack.name}\" and its stickers?", listOf(
        Act(Icon.TRASH, "Delete", danger = true) {
            store.delete(pack.id)
            refresh()
        }
    ))

    private fun showThemeSheet() = showActions("Appearance", listOf(
        Act(Icon.SUN, "Light") { setTheme(ThemeMode.LIGHT) },
        Act(Icon.MOON, "Dark") { setTheme(ThemeMode.DARK) },
        Act(Icon.PHONE, "System") { setTheme(ThemeMode.SYSTEM) }
    ))

    private fun setTheme(mode: ThemeMode) {
        Prefs.setMode(this, mode)
        recreate()
    }

    private fun pickImages(packId: String) {
        pendingPackId = packId
        startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "image/*"
        }, REQ_PICK)
    }

    private fun addToWhatsApp(pack: Pack) {
        val problems = store.problems(pack.id)
        if (problems.isNotEmpty()) {
            showActions("Fix these first", problems.map { Act(Icon.CHECK, it) { } })
            return
        }
        val intent = Intent("com.whatsapp.intent.action.ENABLE_STICKER_PACK")
            .putExtra("sticker_pack_id", pack.id)
            .putExtra("sticker_pack_authority", StickerProvider.AUTHORITY)
            .putExtra("sticker_pack_name", pack.name)
        try {
            startActivityForResult(intent, REQ_WA)
        } catch (e: ActivityNotFoundException) {
            toast("WhatsApp is not installed")
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            REQ_PICK -> if (resultCode == RESULT_OK) data?.data?.let { openEditor(it) }
            REQ_WA -> if (resultCode == RESULT_CANCELED) {
                toast(data?.getStringExtra("validation_error") ?: "WhatsApp rejected this pack")
            }
        }
    }

    private fun openEditor(uri: Uri) {
        val id = pendingPackId ?: return
        startActivity(Intent(this, EditorActivity::class.java)
            .putExtra("uri", uri.toString())
            .putExtra("packId", id)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }

    override fun onResume() {
        super.onResume()
        if (::listBox.isInitialized) refresh()
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
}
