package me.weishu.kernelsu.ui.component

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportFileTypeTest {
    @Test fun webUploadsUseMimeTypesAndExtensions() {
        assertTrue(webFileAccepts(listOf("image/*,.zip"), "pictures.ZIP", "application/zip"))
        assertTrue(webFileAccepts(listOf("image/*"), "image.png", "image/png"))
        assertFalse(webFileAccepts(listOf("image/*,.zip"), "settings.txt", "text/plain"))
        assertTrue(webFileAccepts(emptyList(), "module data", ""))
    }
    @Test
    fun zipPickerAcceptsZipAliasesButNotOtherBinaryFiles() {
        assertTrue(ImportFileType.Zip.accepts("module.ZIP", "application/octet-stream"))
        assertTrue(ImportFileType.Zip.accepts("archive", "application/x-zip-compressed"))
        assertFalse(ImportFileType.Zip.accepts("boot.img", "application/octet-stream"))
        assertFalse(ImportFileType.Zip.accepts("module.zip.bak", "application/octet-stream"))
    }

    @Test
    fun bootAndLkmFiltersDoNotMixBinaryFileTypes() {
        assertTrue(ImportFileType.BootImage.accepts("boot.IMG", "application/octet-stream"))
        assertTrue(ImportFileType.Lkm.accepts("kernel.ko", "application/octet-stream"))
        assertFalse(ImportFileType.BootImage.accepts("kernel.ko", "application/octet-stream"))
        assertFalse(ImportFileType.Lkm.accepts("boot.img", "application/octet-stream"))
    }

    @Test
    fun wallpaperOnlyIncludesFormatsSupportedByTheImporter() {
        assertTrue(ImportFileType.Wallpaper.accepts("wallpaper", "image/webp"))
        assertTrue(ImportFileType.Wallpaper.accepts("wallpaper.JPG", "application/octet-stream"))
        assertFalse(ImportFileType.Wallpaper.accepts("movie.gif", "image/gif"))
        assertTrue(ImportFileType.Image.accepts("sticker", "image/gif"))
        assertFalse(ImportFileType.Image.accepts("module.zip", "application/zip"))
    }
}
