package io.github.jafalter.liftplan

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onRoot
import java.io.File

/** Saves a picture of the screen in `app/build/screens`. */
fun ComposeTestRule.save(name: String) {
    waitForIdle()
    val file = File("build/screens/$name.png").apply { parentFile?.mkdirs() }
    val picture = onRoot().captureToImage().asAndroidBitmap()
    file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
}
