package com.example.stock.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class PreRestoreBackupStoreTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun store() = PreRestoreBackupStore(File(tmp.root, PreRestoreBackupStore.DIR_NAME))

    private fun save(store: PreRestoreBackupStore, content: String) {
        val temp = store.tempFile()
        temp.writeText(content)
        store.commit(temp)
    }

    @Test
    fun `還沒保存過時沒有保存時間`() {
        assertNull(store().savedAt())
    }

    @Test
    fun `保存後有保存時間且暫存檔已刪除`() {
        val store = store()

        save(store, "第一份")

        assertNotNull(store.savedAt())
        assertEquals("第一份", store.file.readText())
        assertEquals(listOf(PreRestoreBackupStore.FILE_NAME), store.file.parentFile!!.list()!!.toList())
    }

    @Test
    fun `再次保存只留最新一份`() {
        val store = store()

        save(store, "第一份")
        save(store, "第二份")

        assertEquals("第二份", store.file.readText())
        assertEquals(1, store.file.parentFile!!.list()!!.size)
    }

    @Test
    fun `暫存檔是空的時不取代舊的那份`() {
        val store = store()
        save(store, "第一份")
        val empty = store.tempFile().apply { writeText("") }

        try {
            store.commit(empty)
            fail("空檔案應該丟出 IOException")
        } catch (e: IOException) {
            // 預期
        }

        assertEquals("第一份", store.file.readText())
        assertFalse(empty.exists())
    }

    @Test
    fun `刪除後沒有保存時間`() {
        val store = store()
        save(store, "第一份")

        store.delete()

        assertNull(store.savedAt())
        assertTrue(!store.file.exists())
    }
}
