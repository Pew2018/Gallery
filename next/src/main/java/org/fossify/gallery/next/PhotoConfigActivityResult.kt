package org.fossify.gallery.next

import android.content.Intent

/** Result extras shared by the config list and the config editor. */
internal object PhotoConfigActivityResult {
    const val EXTRA_ID = "photo_config_id"
    const val EXTRA_NAME = "photo_config_name"

    /** Tells the already-running root to show this config after the list and editor are cleared. */
    const val EXTRA_REVEAL = "photo_config_reveal"

    fun intent(id: String, name: String): Intent =
        Intent()
            .putExtra(EXTRA_ID, id)
            .putExtra(EXTRA_NAME, name)

    fun id(data: Intent?): String? = data?.getStringExtra(EXTRA_ID)?.takeIf { it.isNotBlank() }
}
