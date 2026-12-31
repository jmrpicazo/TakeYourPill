package com.takeyourpill.app.data.local

import com.takeyourpill.app.data.model.DefaultView
import com.takeyourpill.app.data.model.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ConfigStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun createsDefaultConfigAndPersistsUpdates() {
        val file = File(tempFolder.root, "config.json")
        val store = ConfigStore(file)

        assertTrue(file.exists())
        assertEquals(ThemeMode.AUTO, store.current.temaModo)
        assertEquals(DefaultView.SPHERE, store.current.vistaPredeterminada)
        assertFalse(store.current.sincronizacionNube)

        store.update {
            it.copy(
                temaModo = ThemeMode.NIGHT,
                inicioModoNoche = "21:30",
                vistaPredeterminada = DefaultView.TIMELINE,
                sincronizacionNube = true // must be forced false by MVP invariant
            )
        }

        val reloaded = ConfigStore(file)
        assertEquals(ThemeMode.NIGHT, reloaded.current.temaModo)
        assertEquals("21:30", reloaded.current.inicioModoNoche)
        assertEquals(DefaultView.TIMELINE, reloaded.current.vistaPredeterminada)
        assertFalse(reloaded.current.sincronizacionNube)
    }

    @Test
    fun recoversCleanlyFromCorruptJsonFile() {
        val file = File(tempFolder.root, "config.json")
        file.writeText("{ not valid json ")

        val store = ConfigStore(file)
        assertEquals(ThemeMode.AUTO, store.current.temaModo)
        assertEquals("20:00", store.current.inicioModoNoche)
    }
}
