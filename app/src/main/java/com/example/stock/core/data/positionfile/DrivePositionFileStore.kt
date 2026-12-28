package com.example.stock.core.data.positionfile

import com.example.stock.BuildConfig
import com.example.stock.core.domain.positionfile.PositionFileStore
import com.example.stock.core.util.GoogleDriveManager
import com.example.stock.core.util.driveFileNameFor
import com.google.api.client.http.ByteArrayContent
import com.google.api.services.drive.Drive
import com.google.api.services.drive.model.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 部位檔放在使用者 Google 雲端硬碟的「Stock App 部位檔」資料夾，看得到、沒有分享給任何人。
 *
 * accessToken 要有 drive.file 權限：App 只碰得到自己建立的檔案，搜尋結果也只會有 App 建的，
 * 不會動到使用者自己取同樣名字的檔案或資料夾。
 */
@Singleton
class DrivePositionFileStore @Inject constructor(
    private val googleDriveManager: GoogleDriveManager
) : PositionFileStore {

    override suspend fun write(accessToken: String, accountId: Long, content: String) =
        withContext(Dispatchers.IO) {
            val drive = googleDriveManager.getDriveService(accessToken)
            val media = ByteArrayContent(MIME_TYPE, content.toByteArray(Charsets.UTF_8))

            val existing = findFiles(drive)
            val current = existing.firstOrNull { it.appProperties?.get(ACCOUNT_KEY) == accountId.toString() }
            // 別的帳戶留下的（或重複的）先刪掉，之後就算建立失敗，雲端也不會還是舊帳戶的部位
            existing.filter { it.id != current?.id }.forEach { drive.files().delete(it.id).execute() }

            if (current != null) {
                drive.files().update(current.id, null, media).execute()
            } else {
                val metadata = File().apply {
                    name = FILE_NAME
                    mimeType = MIME_TYPE
                    parents = listOf(findOrCreateFolder(drive))
                    appProperties = mapOf(ACCOUNT_KEY to accountId.toString())
                }
                drive.files().create(metadata, media).setFields("id").execute()
            }
            Unit
        }

    override suspend fun delete(accessToken: String) = withContext(Dispatchers.IO) {
        val drive = googleDriveManager.getDriveService(accessToken)
        findFiles(drive).forEach { drive.files().delete(it.id).execute() }
    }

    private fun findFiles(drive: Drive): List<File> =
        drive.files().list()
            .setSpaces("drive")
            .setQ("name = '$FILE_NAME' and mimeType != '$FOLDER_MIME_TYPE' and trashed = false")
            .setFields("files(id, appProperties)")
            .execute()
            .files.orEmpty()

    /** 資料夾被使用者刪掉（丟到垃圾桶）時會重新建一個 */
    private fun findOrCreateFolder(drive: Drive): String {
        val existing = drive.files().list()
            .setSpaces("drive")
            .setQ("name = '$FOLDER_NAME' and mimeType = '$FOLDER_MIME_TYPE' and trashed = false")
            .setFields("files(id)")
            .execute()
            .files?.firstOrNull()
        if (existing != null) return existing.id

        val metadata = File().apply {
            name = FOLDER_NAME
            mimeType = FOLDER_MIME_TYPE
        }
        return drive.files().create(metadata).setFields("id").execute().id
    }

    companion object {
        const val FOLDER_NAME = "Stock App 部位檔"

        /** 依變體區分，正式版和 debug 版不會互相覆蓋：Stock Pro 是 stock_positions.personal.csv */
        val FILE_NAME = driveFileNameFor("stock_positions", BuildConfig.APPLICATION_ID, extension = "csv")

        private const val MIME_TYPE = "text/csv"
        private const val FOLDER_MIME_TYPE = "application/vnd.google-apps.folder"
        private const val ACCOUNT_KEY = "accountId"
    }
}
