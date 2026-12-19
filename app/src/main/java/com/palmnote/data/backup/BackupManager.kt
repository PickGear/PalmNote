package com.palmnote.data.backup

import android.content.Context
import android.os.Environment
import android.util.Xml
import com.palmnote.app.R
import com.palmnote.data.db.AppDatabase
import com.palmnote.data.db.DbKeyStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class BackupManager(
    private val dbKeyStore: DbKeyStore? = null
) {

    /** 校验和缓存：按 (文件名, 大小, mtime) 记忆，避免每次刷新备份列表都全量重哈希大文件。 */
    private data class ChecksumEntry(val length: Long, val lastModified: Long, val checksum: String)
    private val checksumCache = java.util.concurrent.ConcurrentHashMap<String, ChecksumEntry>()

    companion object {
        /** 本机备份目录名（位于 filesDir 下）；调度器据此判断是否已有自动备份。 */
        const val BACKUP_DIR_NAME = "PalmNote"

        /** 旧版加密备份 MAGIC（无版本字段） */
        private const val MAGIC = "PNBK"

        /** 新版加密备份 MAGIC */
        private const val MAGIC_ENCRYPTED_V2 = "PNB2"

        /** 新版明文备份 MAGIC（ZIP + SHA-256 校验） */
        internal const val MAGIC_PLAIN_V3 = "PNB3"
        private const val HASH_SIZE = 32
        private const val LOCK_PREFS_NAME = "app_lock_prefs"

        /** 备份所需最小可用空间（50MB） */
        private const val MIN_FREE_SPACE = 50L * 1024 * 1024

        /** 本机备份（自动 + 手动）默认保留份数 */
        private const val DEFAULT_KEEP_BACKUPS = 7

        /** 恢复前快照默认保留份数：独立计量，不与自动备份抢同一个名额窗口 */
        private const val DEFAULT_KEEP_SNAPSHOTS = 3

        /**
         * 便携数据库密钥条目：ZIP 内存放 Base64 原始 db_key，用于跨设备/重装恢复。
         *
         * **无条件写入**（2026-10-30 定案，用户明确推翻旧的「钥匙和保险箱不同包」契约）：
         * 备份文件必须自包含、换机直接可恢复；保密需求由**可选的备份密码**（整包加密 PNB2）承担，
         * 不再依赖设备绑定的 SQLCipher 密钥。明文备份因此等于明文数据——由用户自行保管文件。
         */
        const val PORTABLE_KEY_ENTRY = "db_key.txt"
        private const val TAG = "BackupManager"

        // 获取备份存储目录：统一使用应用内部存储，其他应用无法读取。
        // 旧版本使用应用专属外部存储，在 Android 10 及以下可被文件管理器读取，明文备份会经此目录外泄。
        private fun getBackupDir(context: Context): File {
            val dir = File(context.filesDir, BACKUP_DIR_NAME)
            if (!dir.exists()) dir.mkdirs()
            return dir
        }

        /**
         * 迁移旧版本遗留在应用专属外部存储（Android/data/<包名>/files/Download/PalmNote）的备份。
         * 只搬不删：复制成功后才删除源文件，目标同名已存在则跳过。失败静默忽略，不影响启动。
         */
        fun migrateLegacyExternalBackups(context: Context) {
            try {
                val legacyDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                    ?.let { File(it, BACKUP_DIR_NAME) } ?: return
                if (!legacyDir.exists()) return
                val targetDir = getBackupDir(context)
                legacyDir.listFiles()?.forEach { file ->
                    if (!file.isFile) return@forEach
                    val dest = File(targetDir, file.name)
                    if (dest.exists()) return@forEach
                    val copied = runCatching { file.copyTo(dest, overwrite = false) }.isSuccess
                    if (copied) runCatching { file.delete() }
                }
            } catch (_: Exception) {
                // 迁移失败不影响功能：新备份已改为写入内部存储
            }
        }
    }

    /**
     * 计算需要清理的旧备份。纯函数便于单元测试；权限校验/IO 由调用方负责。
     *
     * 两个池子分开数：
     * - **可轮转池**（自动备份 / 手动备份 / 旧版遗留）：保留最新 [keep] 份；
     * - **快照池**（恢复前快照）：保留最新 [snapshotKeep] 份。
     *
     * 分开的原因：恢复前快照是「恢复失败后把数据找回来」的唯一退路，却和每天新增一份的
     * 自动备份共用同一个名额窗口。混在一起算，用户只要连续几天不清库或反复恢复，
     * 这份救命的快照就会被挤出窗口删掉——而那正是最需要它的时刻。
     */
    internal fun selectBackupsToPrune(
        files: List<File>,
        keep: Int = DEFAULT_KEEP_BACKUPS,
        snapshotKeep: Int = DEFAULT_KEEP_SNAPSHOTS
    ): List<File> {
        val (snapshots, rotatable) = files.partition {
            BackupKind.fromFileName(it.name) == BackupKind.SNAPSHOT
        }
        fun expired(pool: List<File>, limit: Int): List<File> = pool.sortedByDescending { it.lastModified() }.drop(limit.coerceAtLeast(0))
        return expired(rotatable, keep) + expired(snapshots, snapshotKeep)
    }

    // 创建备份：打包 DB 一致快照 + 图片 + DataStore + 应用锁 SharedPreferences 为 ZIP，支持可选加密。
    // [kind] 决定文件名里的身份段 —— 它同时决定这份包是否参与轮转、以及界面上如何标识它。
    fun createBackup(
        context: Context,
        db: AppDatabase,
        password: String? = null,
        kind: BackupKind = BackupKind.MANUAL
    ): File {
        val timestamp = System.currentTimeMillis()
        val backupFile = File(getBackupDir(context), BackupKind.fileNameOf(kind, timestamp))

        // 低存储预检：可用空间不足时提前失败，避免写一半
        val usable = getBackupDir(context).usableSpace
        if (usable < MIN_FREE_SPACE) {
            throw java.io.IOException("存储空间不足（可用 ${usable / (1024 * 1024)}MB，至少需 ${MIN_FREE_SPACE / (1024 * 1024)}MB）")
        }

        // 创建临时ZIP文件（UUID 命名避免并发冲突）
        val tempZip = File(context.cacheDir, "temp_backup_${java.util.UUID.randomUUID()}.zip")
        try {
            createZipFile(context, db, tempZip)

            // 如果有密码，加密ZIP文件（流式处理避免OOM）
            if (!password.isNullOrBlank()) {
                val salt = CryptoUtils.generateSalt()
                val key = CryptoUtils.deriveKey(password, salt)
                FileOutputStream(backupFile).use { fos ->
                    fos.write(MAGIC_ENCRYPTED_V2.toByteArray())
                    fos.write(salt)
                    FileInputStream(tempZip).use { fis -> CryptoUtils.encryptStream(fis, fos, key) }
                }
            } else {
                // 无密码：写入 MAGIC + ZIP 内容 + SHA-256 完整性校验
                FileOutputStream(backupFile).use { fos ->
                    fos.write(MAGIC_PLAIN_V3.toByteArray())
                    val digest = java.security.MessageDigest.getInstance("SHA-256")
                    FileInputStream(tempZip).use { fis ->
                        val buf = ByteArray(8192)
                        var read: Int
                        while (fis.read(buf).also { read = it } != -1) {
                            fos.write(buf, 0, read)
                            digest.update(buf, 0, read)
                        }
                    }
                    fos.write(digest.digest())
                }
            }
        } finally {
            // 无论成功失败都清理临时文件
            if (tempZip.exists()) tempZip.delete()
        }
        return backupFile
    }

    // 创建ZIP文件；便携密钥条目**无条件写入**（见 addPortableKeyEntry 的定案说明）。
    private fun createZipFile(context: Context, db: AppDatabase, zipFile: File) {
        // 先做 WAL checkpoint 再复制主库文件，保证快照一致（避免 -wal/-shm 与主库不一致）
        val snapshot = File(context.cacheDir, "db_snapshot_${System.currentTimeMillis()}")
        val hasSnapshot = checkpointAndSnapshot(context, db, snapshot)

        ZipOutputStream(FileOutputStream(zipFile)).use { zipOut ->
            writeZipEntries(context, zipOut, snapshot, hasSnapshot)
        }

        if (hasSnapshot) snapshot.delete()
    }

    /** 写入备份 ZIP 的各类条目；条目前缀与恢复侧 [extractEntry] 的分发一一对应。 */
    private fun writeZipEntries(
        context: Context,
        zipOut: ZipOutputStream,
        snapshot: File,
        hasSnapshot: Boolean
    ) {
        addMainDbToZip(context, zipOut, snapshot, hasSnapshot) // 1. 主库
        addVaultDbToZip(context, zipOut) // 2. 密码本库
        addDirectoryToZip(zipOut, File(context.filesDir, "datastore"), "prefs") // 3. DataStore
        addDirectoryToZip(zipOut, File(context.filesDir, "images"), "images") // 4. 图片
        addDirectoryToZip(zipOut, File(context.filesDir, "vault_avatars"), "vault-images") // 5. 密码本图片
        addDirectoryToZip(zipOut, File(context.filesDir, "avatars"), "avatars") // 6. 头像（我的页 / 生日记录）
        // 7. 自定义图标与卡面背景（账户 / 账本 / 分类）
        addDirectoryToZip(zipOut, File(context.filesDir, "wallet_icons"), "wallet-icons")
        addDirectoryToZip(zipOut, File(context.filesDir, "wallet_backgrounds"), "wallet-backgrounds")
        addDirectoryToZip(zipOut, File(context.filesDir, "book_icons"), "book-icons")
        addDirectoryToZip(zipOut, File(context.filesDir, "category_icons"), "category-icons")
        addSharedPrefsToZip(context, zipOut) // 6/7. 应用锁 + db_key
        addPortableKeyEntry(zipOut) // 8. 便携密钥（无条件写入，见类内定案说明）
    }

    /** 打包主库：优先用 WAL checkpoint 后的一致快照，checkpoint 未完成时回退为 db + wal + shm 三件套。 */
    private fun addMainDbToZip(context: Context, zipOut: ZipOutputStream, snapshot: File, hasSnapshot: Boolean) {
        if (hasSnapshot) {
            addFileToZip(zipOut, snapshot, "db/${AppDatabase.DATABASE_NAME}")
            return
        }
        val dbFile = context.getDatabasePath(AppDatabase.DATABASE_NAME)
        if (dbFile.exists()) addFileToZip(zipOut, dbFile, "db/${AppDatabase.DATABASE_NAME}")
        for (suffix in listOf("-wal", "-shm")) {
            val sidecar = File(dbFile.path + suffix)
            if (sidecar.exists()) addFileToZip(zipOut, sidecar, "db/${AppDatabase.DATABASE_NAME}$suffix")
        }
    }

    /** 打包目录下的全部文件，条目名为 `<entryPrefix>/<文件名>`。 */
    private fun addDirectoryToZip(zipOut: ZipOutputStream, dir: File, entryPrefix: String) {
        if (!dir.exists()) return
        dir.listFiles()?.forEach { file ->
            addFileToZip(zipOut, file, "$entryPrefix/${file.name}")
        }
    }

    /**
     * 打包 shared_prefs：应用锁（PIN salt/锁定状态）与 Keystore 包裹的 db_key。
     * 二者缺失分别导致恢复后旧版 PIN 无法验证、加密库无法解密。
     */
    private fun addSharedPrefsToZip(context: Context, zipOut: ZipOutputStream) {
        val sharedPrefsDir = File(context.applicationInfo.dataDir, "shared_prefs")
        for (name in listOf("$LOCK_PREFS_NAME.xml", "${DbKeyStore.PREFS_NAME}.xml")) {
            val prefs = File(sharedPrefsDir, name)
            if (prefs.exists()) addFileToZip(zipOut, prefs, "shared_prefs/$name")
        }
    }

    /** 打包密码本独立库：带 -wal/-shm 一起保证一致性；缺失会导致恢复后密码本条目丢失。 */
    private fun addVaultDbToZip(context: Context, zipOut: ZipOutputStream) {
        val vaultDb = context.getDatabasePath(com.palmnote.feature.vault.VaultDatabase.DATABASE_NAME)
        if (!vaultDb.exists()) return
        addFileToZip(zipOut, vaultDb, "vault-db/${com.palmnote.feature.vault.VaultDatabase.DATABASE_NAME}")
        for (suffix in listOf("-wal", "-shm")) {
            val sidecar = File(vaultDb.path + suffix)
            if (sidecar.exists()) {
                addFileToZip(zipOut, sidecar, "vault-db/${com.palmnote.feature.vault.VaultDatabase.DATABASE_NAME}$suffix")
            }
        }
    }

    /** 写入便携密钥条目；Keystore 不可用时跳过，不影响本机恢复（仍走 wrapped key）。 */
    private fun addPortableKeyEntry(zipOut: ZipOutputStream) {
        val keyStore = dbKeyStore ?: return
        try {
            val rawKey = keyStore.getOrCreateKey()
            zipOut.putNextEntry(ZipEntry(PORTABLE_KEY_ENTRY))
            zipOut.write(android.util.Base64.encodeToString(rawKey, android.util.Base64.NO_WRAP).toByteArray())
            zipOut.closeEntry()
        } catch (_: Exception) {
            android.util.Log.w(TAG, "createBackup: 便携密钥写入失败，跳过（不影响本机恢复）")
        }
    }

    // 执行 WAL checkpoint 并复制主库为一致快照；失败或 checkpoint 未完成（busy>0）返回 false，
    // 由调用方回退为原始 db+wal+shm 打包，避免遗漏尚未并入主库的 WAL 页导致备份丢数据
    private fun checkpointAndSnapshot(context: Context, db: AppDatabase, target: File): Boolean {
        return try {
            val busy = db.openHelper.writableDatabase
                .query("PRAGMA wal_checkpoint(TRUNCATE)")
                .use { cursor ->
                    if (cursor.moveToFirst()) cursor.getInt(0) else -1
                }
            if (busy != 0) return false
            val dbFile = context.getDatabasePath(AppDatabase.DATABASE_NAME)
            if (!dbFile.exists()) return false
            // 持排他事务复制：checkpoint 与复制之间若有并发写入/自动 checkpoint，
            // 主库页可能在复制中途被改写，产生撕裂快照；事务内复制可阻塞本进程其他写入
            val sqlDb = db.openHelper.writableDatabase
            sqlDb.beginTransaction()
            try {
                // TRUNCATE checkpoint 后 -wal 应为 0 字节；此时若非空说明 checkpoint 与
                // 开事务之间有并发提交，主库文件是过时快照 → 回退到 db+wal+shm 打包路径
                val wal = File(dbFile.path + "-wal")
                if (wal.exists() && wal.length() > 0) return false
                dbFile.copyTo(target, overwrite = true)
                sqlDb.setTransactionSuccessful()
            } finally {
                sqlDb.endTransaction()
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    // 恢复备份：解压 ZIP 覆盖对应数据，支持可选解密
    fun restoreBackup(context: Context, backupFile: File, password: String? = null) {
        if (backupFile.length() == 0L) {
            throw IllegalArgumentException(context.getString(R.string.backup_error_corrupted))
        }

        val magic = readMagic(backupFile)
        val tempZip = File(context.cacheDir, "temp_restore.zip")

        try {
            when {
                // 加密备份（旧 PNBK / 新 PNB2）
                magic == MAGIC || magic == MAGIC_ENCRYPTED_V2 -> {
                    if (password.isNullOrBlank()) {
                        throw IllegalArgumentException(context.getString(com.palmnote.app.R.string.backup_password_required))
                    }
                    decryptEncryptedToTemp(context, backupFile, password, tempZip)
                    restoreFromZipWithPlan(context, tempZip)
                }
                // 新明文备份：PNB3 + ZIP + SHA-256 校验
                magic == MAGIC_PLAIN_V3 -> {
                    extractPlainWithChecksum(backupFile, tempZip)
                    restoreFromZipWithPlan(context, tempZip)
                }
                // 旧明文备份：纯 ZIP。连 ZIP 头都没有的文件直接按损坏处理，
                // 别把底层 ZipException 原样抛给用户
                else -> restorePlainLegacy(context, backupFile)
            }
        } finally {
            // 无论成功失败都清理临时文件
            if (tempZip.exists()) tempZip.delete()
        }
    }

    /**
     * 解密整包到临时 ZIP：先用当前迭代，失败再用旧版本（100k）迭代重试以兼容旧备份。
     * 两次都失败时把底层异常翻译成用户能行动的话：GCM 校验不过 = 密码不对**或文件损坏**
     * （AEAD 下二者不可区分）；其余（截断/IO）按损坏处理。不翻译的话用户会看到
     * AEADBadTagException 这类原始异常。
     *
     * 只有「标签校验失败」才值得用旧迭代重试——读取阶段就失败（读 IV 不足、流截断）
     * 换个迭代数也救不回来，直接报损坏，别让用户对着一个坏文件反复试密码。
     */
    private fun decryptEncryptedToTemp(context: Context, backupFile: File, password: String, tempZip: File) {
        val current = runCatching { decryptToTemp(backupFile, password, tempZip, CryptoUtils.CURRENT_PBKDF2_ITERATIONS) }
        if (current.isSuccess) return
        if (tempZip.exists()) tempZip.delete()
        val firstFailure = current.exceptionOrNull()
        if (firstFailure !is javax.crypto.AEADBadTagException) {
            throw IllegalArgumentException(context.getString(R.string.backup_error_corrupted), firstFailure)
        }
        val legacyFailure = runCatching {
            decryptToTemp(backupFile, password, tempZip, CryptoUtils.LEGACY_PBKDF2_ITERATIONS)
        }.exceptionOrNull() ?: return
        // 两种迭代数都校验失败：密码错与文件损坏在 GCM 下无法区分，如实说，别替用户下结论
        val messageRes = if (legacyFailure is javax.crypto.AEADBadTagException) {
            R.string.backup_password_wrong_or_corrupted
        } else {
            R.string.backup_error_corrupted
        }
        throw IllegalArgumentException(context.getString(messageRes), legacyFailure)
    }

    /** 旧明文备份路径（纯 ZIP，无魔数无校验和）：先验 ZIP 头再走恢复。 */
    private fun restorePlainLegacy(context: Context, backupFile: File) {
        if (!isZipFile(backupFile)) {
            throw IllegalArgumentException(context.getString(R.string.backup_error_corrupted))
        }
        restoreFromZipWithPlan(context, backupFile)
    }

    /** 规划 db_key 恢复方案并执行 ZIP 恢复；方案不可行时在写盘前抛错。 */
    private fun restoreFromZipWithPlan(context: Context, zipFile: File) {
        when (val plan = planDbKeyRestore(zipFile)) {
            is DbKeyPlan.Unsupported -> throw IllegalArgumentException(
                context.getString(R.string.backup_error_cross_device)
            )
            is DbKeyPlan.SameDevice -> restoreFromZip(context, zipFile, skipDbKeyPrefs = false)
            is DbKeyPlan.Portable -> {
                // 跳过备份中的 wrapped key 条目（本机解不开），恢复后用本机 Keystore 重新包裹导入。
                //
                // 顺序的代价要说清：库文件此时**已被备份内容覆盖**，若 importRawKey 再失败，本机
                // 旧密钥解不开新库，应用内数据在重开库时不可读——唯一退路是恢复前自动快照
                // （SNAPSHOT 备份，独立轮转池，不会被日常备份挤掉）。所以这里必须把「用快照恢复」
                // 明确交给用户，不能只丢一句「恢复失败」。
                restoreFromZip(context, zipFile, skipDbKeyPrefs = true)
                try {
                    dbKeyStore?.importRawKey(plan.rawKey)
                } catch (e: Exception) {
                    throw IllegalStateException(context.getString(R.string.backup_error_key_import_failed), e)
                }
            }
        }
    }

    private fun readMagic(backupFile: File): String = try {
        FileInputStream(backupFile).use { fis ->
            val magic = ByteArray(4)
            if (fis.read(magic) != 4) "" else String(magic)
        }
    } catch (_: Exception) {
        ""
    }

    /** 是否为标准 ZIP 头（PK\x03\x04）：旧明文备份路径的前置校验。 */
    private fun isZipFile(file: File): Boolean = try {
        FileInputStream(file).use { fis ->
            val head = ByteArray(4)
            fis.read(head) == 4 && head.contentEquals(byteArrayOf(0x50, 0x4B, 0x03, 0x04))
        }
    } catch (_: Exception) {
        false
    }

    /** 提取 PNB3 明文 ZIP 并验证末尾 SHA-256 校验和 */
    @Suppress("NestedBlockDepth", "ThrowsCount", "UseRequire")
    private fun extractPlainWithChecksum(backupFile: File, tempZip: File) {
        val fileLen = backupFile.length()
        val zipLen = fileLen - 4 - HASH_SIZE
        if (zipLen <= 0) throw IllegalArgumentException("备份文件损坏")
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        FileInputStream(backupFile).use { fis ->
            val magic = ByteArray(4)
            fis.read(magic)
            FileOutputStream(tempZip).use { fos ->
                val buf = ByteArray(8192)
                var remaining = zipLen
                while (remaining > 0) {
                    val read = fis.read(buf, 0, minOf(buf.size.toLong(), remaining).toInt())
                    if (read < 0) throw java.io.IOException("备份文件截断")
                    fos.write(buf, 0, read)
                    digest.update(buf, 0, read)
                    remaining -= read
                }
            }
            val expected = ByteArray(HASH_SIZE)
            if (fis.read(expected) != HASH_SIZE) throw java.io.IOException("备份文件截断")
            if (!java.security.MessageDigest.isEqual(digest.digest(), expected)) {
                throw java.io.IOException("备份完整性校验失败")
            }
        }
    }

    private fun decryptToTemp(backupFile: File, password: String, tempZip: File, iterations: Int) {
        FileInputStream(backupFile).use { fis ->
            val magic = ByteArray(4)
            fis.read(magic)
            val salt = ByteArray(16)
            fis.read(salt)
            val key = CryptoUtils.deriveKey(password, salt, iterations)
            FileOutputStream(tempZip).use { fos -> CryptoUtils.decryptStream(fis, fos, key) }
        }
    }

    /**
     * 数据库密钥恢复方案（跨设备/重装兼容）：
     * - [SAME_DEVICE]：备份中 wrapped key 本机 Keystore 能解开 → 原样恢复 prefs 条目；
     * - [PORTABLE]：本机解不开（换机/重装），但备份含便携密钥 → 跳过 prefs 条目，
     *   恢复完成后用 [DbKeyStore.importRawKey] 以本机 Keystore 重新包裹导入；
     * - [UNSUPPORTED]：备份由旧版本创建且无便携密钥（2026-10-30 前的备份都没有），
     *   本机也没有当初的密钥 → 数据库解不开，写盘前拦截并给出可行动的提示。
     */
    internal sealed interface DbKeyPlan {
        data object SameDevice : DbKeyPlan
        class Portable(val rawKey: ByteArray) : DbKeyPlan
        data object Unsupported : DbKeyPlan
    }

    internal fun planDbKeyRestore(zipFile: File): DbKeyPlan {
        val keyStore = dbKeyStore ?: return DbKeyPlan.SameDevice
        val wrapped = readZipEntryText(zipFile, "shared_prefs/${DbKeyStore.PREFS_NAME}.xml")
            ?.let { parseDbKeyFromPrefsXml(it) }
            ?: return DbKeyPlan.SameDevice // 无密钥条目：无加密库或极旧备份，按原样恢复
        if (keyStore.canDecryptWrappedKey(wrapped)) return DbKeyPlan.SameDevice

        // 本机解不开 → 依赖便携密钥
        return portableKeyFrom(zipFile) ?: DbKeyPlan.Unsupported
    }

    /** 读取并校验便携密钥条目，合法返回 Portable 方案，缺失/非法返回 null。 */
    private fun portableKeyFrom(zipFile: File): DbKeyPlan.Portable? {
        val b64 = readZipEntryText(zipFile, PORTABLE_KEY_ENTRY)?.trim()
            ?: return null
        val rawKey = runCatching { android.util.Base64.decode(b64, android.util.Base64.NO_WRAP) }
            .getOrNull() ?: return null
        if (rawKey.size != DbKeyStore.KEY_SIZE) return null
        return DbKeyPlan.Portable(rawKey)
    }

    /** 读取 ZIP 中指定条目的完整文本；条目缺失返回 null。 */
    private fun readZipEntryText(zipFile: File, entryName: String): String? {
        return try {
            ZipInputStream(FileInputStream(zipFile)).use { zipIn ->
                var entry = zipIn.nextEntry
                while (entry != null) {
                    if (entry.name == entryName) {
                        return@use zipIn.readBytes().toString(Charsets.UTF_8)
                    }
                    zipIn.closeEntry()
                    entry = zipIn.nextEntry
                }
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    /** 解析 SharedPreferences XML，提取 db_key 值（Base64）。 */
    private fun parseDbKeyFromPrefsXml(xml: String): String? {
        return try {
            val parser = Xml.newPullParser()
            parser.setInput(xml.reader())
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG &&
                    parser.name == "string" &&
                    parser.getAttributeValue(null, "name") == DbKeyStore.KEY_NAME
                ) {
                    return parser.nextText()
                }
                event = parser.next()
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    // 从ZIP文件恢复（带回滚保护）；skipDbKeyPrefs 用于跨设备便携密钥恢复时跳过本机解不开的 wrapped key
    private fun restoreFromZip(context: Context, zipFile: File, skipDbKeyPrefs: Boolean) {
        val dirs = RestoreDirs(
            dbDir = context.getDatabasePath(AppDatabase.DATABASE_NAME).parentFile?.canonicalFile
                ?: throw IllegalStateException("数据库目录不可用"),
            prefsDir = File(context.filesDir, "datastore").canonicalFile,
            imagesDir = File(context.filesDir, "images").canonicalFile,
            vaultImagesDir = File(context.filesDir, "vault_avatars").canonicalFile,
            avatarsDir = File(context.filesDir, "avatars").canonicalFile,
            walletIconsDir = File(context.filesDir, "wallet_icons").canonicalFile,
            walletBackgroundsDir = File(context.filesDir, "wallet_backgrounds").canonicalFile,
            bookIconsDir = File(context.filesDir, "book_icons").canonicalFile,
            categoryIconsDir = File(context.filesDir, "category_icons").canonicalFile,
            sharedPrefsDir = File(context.applicationInfo.dataDir, "shared_prefs").canonicalFile,
            rollbackDir = File(context.cacheDir, "restore_rollback_${System.currentTimeMillis()}")
        )
        val backedUpFiles = backupCurrentData(dirs)
        try {
            extractEntries(context, zipFile, dirs, skipDbKeyPrefs)
            // WAL（2026-10-18 起开启）：备份可能只含主库（checkpoint 快照路径，zip 里没有 -wal/-shm）。
            // 此时本地残留的侧车文件属于**旧库**，SQLite 会把它当成刚恢复主库的未提交数据
            // → 数据损坏。所以备份里没有的侧车一律删除（删除前已由 backupCurrentData 拷进回滚目录）。
            purgeSidecarsNotInBackup(zipFile, dirs.dbDir)
        } catch (e: Exception) {
            rollbackRestore(backedUpFiles, dirs)
            throw e
        } finally {
            dirs.rollbackDir.deleteRecursively()
        }
    }

    /**
     * 删除备份里不存在的 `-wal` / `-shm` 侧车文件（主库与密码本库各一套）。
     *
     * 只在恢复流程用：备份是「某一时刻的快照」，本地残留的侧车不属于这个快照。
     * 读不到 ZIP 条目列表时**不删**——宁可保留残留（下次打开由 SQLite 自行判定），
     * 也不要在不确定的情况下删掉可能属于快照的文件。
     */
    private fun purgeSidecarsNotInBackup(zipFile: File, dbDir: File) {
        // 不用 zip.entries().toList()：Kotlin stdlib 只给 Enumeration 提供了 iterator() 扩展，
        // 没有 toList()（实测 javap 核对过 stdlib），这么写会编译失败。
        val entries = runCatching {
            java.util.zip.ZipFile(zipFile).use { zip ->
                val names = HashSet<String>()
                val iterator = zip.entries()
                while (iterator.hasMoreElements()) names.add(iterator.nextElement().name)
                names
            }
        }.getOrNull() ?: return
        val databases = listOf(
            "db/" to AppDatabase.DATABASE_NAME,
            "vault-db/" to com.palmnote.feature.vault.VaultDatabase.DATABASE_NAME
        )
        for ((prefix, dbName) in databases) {
            for (suffix in listOf("-wal", "-shm")) {
                if (entries.contains("$prefix$dbName$suffix")) continue
                val sidecar = File(dbDir, dbName + suffix)
                if (sidecar.exists() && !sidecar.delete()) {
                    android.util.Log.w(TAG, "purgeSidecarsNotInBackup: 删除 ${sidecar.name} 失败")
                }
            }
        }
    }

    /** 恢复涉及的目标目录与回滚目录。 */
    private class RestoreDirs(
        val dbDir: File,
        val prefsDir: File,
        val imagesDir: File,
        val vaultImagesDir: File,
        val avatarsDir: File,
        val walletIconsDir: File,
        val walletBackgroundsDir: File,
        val bookIconsDir: File,
        val categoryIconsDir: File,
        val sharedPrefsDir: File,
        val rollbackDir: File
    ) {
        fun all(): List<File> = listOf(
            dbDir, prefsDir, imagesDir, vaultImagesDir, avatarsDir,
            walletIconsDir, walletBackgroundsDir, bookIconsDir, categoryIconsDir,
            sharedPrefsDir
        )
    }

    // Phase 1: 备份现有文件到回滚目录；失败则清理回滚目录并中止恢复
    private fun backupCurrentData(dirs: RestoreDirs): List<File> {
        val backedUpFiles = mutableListOf<File>()
        try {
            for (dir in dirs.all()) {
                if (!dir.exists()) continue
                dir.listFiles()?.forEach { file ->
                    file.copyTo(File(dirs.rollbackDir, file.name), overwrite = true)
                    backedUpFiles.add(file)
                }
            }
        } catch (e: Exception) {
            dirs.rollbackDir.deleteRecursively()
            throw java.io.IOException("Failed to backup current data before restore", e)
        }
        return backedUpFiles
    }

    // Phase 2: 遍历 ZIP 条目逐个解压
    private fun extractEntries(context: Context, zipFile: File, dirs: RestoreDirs, skipDbKeyPrefs: Boolean) {
        var recognized = 0
        ZipInputStream(FileInputStream(zipFile)).use { zipIn ->
            var entry = zipIn.nextEntry
            while (entry != null) {
                if (extractEntry(zipIn, entry.name, dirs, skipDbKeyPrefs)) recognized++
                zipIn.closeEntry()
                entry = zipIn.nextEntry
            }
        }
        // 一个备份前缀都没命中：这是个普通 ZIP 而不是掌记备份。
        // 不拦的话会「恢复成功」却什么都没换，用户以为数据回来了。
        if (recognized == 0) {
            throw IllegalArgumentException(
                context.getString(com.palmnote.app.R.string.backup_error_corrupted)
            )
        }
    }

    /** 按条目前缀分发解压；跨设备便携密钥模式下跳过备份的 wrapped key 条目。返回是否命中备份条目。 */
    private fun extractEntry(zipIn: ZipInputStream, entryName: String, dirs: RestoreDirs, skipDbKeyPrefs: Boolean): Boolean {
        val cleanName = entryName.substringAfter('/')
        return when {
            entryName.startsWith("db/") -> extractSafe(zipIn, cleanName, dirs.dbDir)
            // 密码本独立库，同样落在 databases 目录，由 dbDir 回滚保护覆盖
            entryName.startsWith("vault-db/") -> extractSafe(zipIn, cleanName, dirs.dbDir)
            entryName.startsWith("prefs/") -> extractSafe(zipIn, cleanName, dirs.prefsDir)
            entryName.startsWith("images/") -> extractSafe(zipIn, cleanName, dirs.imagesDir)
            entryName.startsWith("vault-images/") -> extractSafe(zipIn, cleanName, dirs.vaultImagesDir)
            entryName.startsWith("avatars/") -> extractSafe(zipIn, cleanName, dirs.avatarsDir)
            entryName.startsWith("wallet-icons/") -> extractSafe(zipIn, cleanName, dirs.walletIconsDir)
            entryName.startsWith("wallet-backgrounds/") -> extractSafe(zipIn, cleanName, dirs.walletBackgroundsDir)
            entryName.startsWith("book-icons/") -> extractSafe(zipIn, cleanName, dirs.bookIconsDir)
            entryName.startsWith("category-icons/") -> extractSafe(zipIn, cleanName, dirs.categoryIconsDir)
            entryName.startsWith("shared_prefs/") -> {
                if (skipDbKeyPrefs && cleanName == "${DbKeyStore.PREFS_NAME}.xml") {
                    false
                } else {
                    extractSafe(zipIn, cleanName, dirs.sharedPrefsDir)
                }
            }
            else -> false
        }
    }

    /** 安全校验后解压单个条目：拒绝路径穿越，目标必须位于目标目录内。返回是否真的解压。 */
    private fun extractSafe(zipIn: ZipInputStream, cleanName: String, targetDir: File): Boolean {
        if (cleanName.contains("..") || cleanName.startsWith("/")) return false
        val targetFile = File(targetDir, cleanName).canonicalFile
        if (!targetFile.canonicalPath.startsWith(targetDir.canonicalPath)) return false
        targetFile.parentFile?.mkdirs()
        extractFile(zipIn, targetFile)
        return true
    }

    // 恢复失败回滚：还原已备份文件，并清理恢复过程新产生的 -wal/-shm 残留，
    // 避免旧主库与新 WAL 混用导致数据损坏
    private fun rollbackRestore(backedUpFiles: List<File>, dirs: RestoreDirs) {
        for (file in backedUpFiles) {
            val backupFile = File(dirs.rollbackDir, file.name)
            if (backupFile.exists()) {
                try {
                    backupFile.copyTo(file, overwrite = true)
                } catch (e: Exception) {
                    android.util.Log.w(TAG, "rollbackRestore: 回滚 ${file.name} 失败，数据可能不一致", e)
                }
            }
        }
        for (dir in dirs.all()) {
            deleteWalResidue(backedUpFiles, dir)
        }
    }

    /** 删除回滚目录没有对应副本的 -wal/-shm 残留文件。 */
    private fun deleteWalResidue(backedUpFiles: List<File>, dir: File) {
        dir.listFiles()?.forEach { file ->
            val isResidue = file.name.endsWith("-wal") || file.name.endsWith("-shm")
            val wasBackedUp = backedUpFiles.any { it.canonicalPath == file.canonicalPath }
            if (isResidue && !wasBackedUp) {
                try {
                    file.delete()
                } catch (e: Exception) {
                    android.util.Log.w(TAG, "deleteWalResidue: 删除 ${file.name} 失败", e)
                }
            }
        }
    }

    // 恢复前自动备份。用 SNAPSHOT 身份：它不参与自动轮转，用户也不该在"整理备份"时误删它
    fun createPreRestoreBackup(context: Context, db: AppDatabase): File = createBackup(context, db, null, BackupKind.SNAPSHOT)

    // 列出所有备份文件（IO：文件扫描 + SHA-256 校验和计算）
    suspend fun listBackups(context: Context): List<BackupInfo> = withContext(Dispatchers.IO) {
        val dir = getBackupDir(context)
        dir.listFiles { file -> file.extension == "palmnote" }
            ?.map { file ->
                BackupInfo(
                    fileName = file.name,
                    filePath = file.absolutePath,
                    // 部分文件系统（恢复/迁移后）不保留修改时间，回退到文件名内嵌的创建时间
                    date = file.lastModified().takeIf { it > 0L }
                        ?: BackupKind.timestampFromFileName(file.name),
                    size = file.length(),
                    checksum = cachedChecksum(file),
                    kind = BackupKind.fromFileName(file.name)
                )
            }
            ?.sortedByDescending { it.date }
            ?: emptyList()
    }

    /** 删除备份文件；返回是否删除成功（文件本就不存在视为成功，无需删除）。 */
    fun deleteBackup(file: File): Boolean = !file.exists() || runCatching { file.delete() }.getOrDefault(false)

    // 清理旧备份：可轮转池保留 [keep] 份、快照池保留 [snapshotKeep] 份，其余删除
    suspend fun cleanupOldBackups(
        context: Context,
        keep: Int = DEFAULT_KEEP_BACKUPS,
        snapshotKeep: Int = DEFAULT_KEEP_SNAPSHOTS
    ) = withContext(Dispatchers.IO) {
        val files: List<File> = getBackupDir(context).listFiles()
            ?.filter { it.isFile && it.extension == "palmnote" }
            ?: emptyList()
        selectBackupsToPrune(files, keep, snapshotKeep).forEach { file ->
            if (file.exists() && !file.delete()) {
                android.util.Log.w(TAG, "cleanupOldBackups: failed to delete ${file.name}")
            }
        }
    }

    /** 优先命中缓存；文件未变（大小+mtime 均一致）时直接返回上次结果。 */
    private suspend fun cachedChecksum(file: File): String {
        checksumCache[file.name]?.let { cached ->
            if (cached.length == file.length() && cached.lastModified == file.lastModified()) {
                return cached.checksum
            }
        }
        return calculateChecksum(file).also {
            checksumCache[file.name] = ChecksumEntry(file.length(), file.lastModified(), it)
        }
    }

    // 计算文件 SHA-256 校验和（IO；仅用于完整性展示，非加密用途）
    suspend fun calculateChecksum(file: File): String = withContext(Dispatchers.IO) {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { fis ->
            val buffer = ByteArray(8192)
            var bytesRead: Int
            while (fis.read(buffer).also { bytesRead = it } != -1) {
                digest.update(buffer, 0, bytesRead)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }

    // 添加文件到 ZIP
    private fun addFileToZip(zipOut: ZipOutputStream, file: File, entryName: String) {
        zipOut.putNextEntry(ZipEntry(entryName))
        FileInputStream(file).use { fis ->
            fis.copyTo(zipOut)
        }
        zipOut.closeEntry()
    }

    // 从 ZIP 解压文件
    private fun extractFile(zipIn: ZipInputStream, targetFile: File) {
        FileOutputStream(targetFile).use { fos ->
            zipIn.copyTo(fos)
        }
    }
}
