package com.palmnote.di

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import com.palmnote.data.LifeDataSeeder
import com.palmnote.data.backup.BackupRepository
import com.palmnote.data.datastore.PreferencesManager
import com.palmnote.data.db.AppDatabase
import com.palmnote.data.db.DbKeyStore
import com.palmnote.data.db.EncryptedOpenHelperFactory
import com.palmnote.data.db.dao.*
import com.palmnote.data.db.entity.*
import com.palmnote.data.export.CsvDataExporter
import com.palmnote.data.lock.AppLockManager
import com.palmnote.data.repository.*
import com.palmnote.data.sync.CalendarSyncManager
import com.palmnote.di.ApplicationScope
import com.palmnote.domain.repository.*
import com.palmnote.domain.service.TriggerEngine
import dagger.Module
import dagger.Provides
import dagger.Binds
import dagger.multibindings.IntoSet
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Provides
    @Singleton
    fun provideAppLockManager(
        @ApplicationContext context: Context,
        preferencesManager: PreferencesManager
    ): AppLockManager = AppLockManager(context, preferencesManager)

    @Provides
    @Singleton
    fun provideCsvDataExporter(
        @ApplicationContext context: Context,
        db: AppDatabase,
        preferencesManager: PreferencesManager
    ): CsvDataExporter = CsvDataExporter(context, db, preferencesManager)

    @Provides
    @Singleton
    fun provideBackupRepository(
        @ApplicationContext context: Context,
        db: AppDatabase,
        dbKeyStore: DbKeyStore,
        vaultDb: com.palmnote.feature.vault.VaultDatabase
    ): BackupRepository = BackupRepository(context, db, dbKeyStore, vaultDb)

    @Provides
    @Singleton
    fun provideCalendarSyncManager(
        @ApplicationContext context: Context,
        anniversaryRepository: AnniversaryRepository
    ,
        lifeItemRepository: LifeItemRepository): CalendarSyncManager = CalendarSyncManager(context, anniversaryRepository, lifeItemRepository)

    @Provides
    @Singleton
    fun provideTriggerEngine(
        @ApplicationContext context: Context,
        lifeItemRepository: LifeItemRepository,
        crossLinkRepository: CrossLinkRepository,
        @ApplicationScope scope: CoroutineScope
    ): TriggerEngine = TriggerEngine(context, javax.inject.Provider { lifeItemRepository }, crossLinkRepository, scope)

    @Provides
    @Singleton
    fun provideLifeDataSeeder(
        @ApplicationContext context: Context,
        lifeTemplateRepository: LifeTemplateRepository,
        appDatabase: AppDatabase
    ): LifeDataSeeder =
        LifeDataSeeder(
            context,
            lifeTemplateRepository,
            appDatabase,
            context.getSharedPreferences("builtin_template_sync", Context.MODE_PRIVATE)
        )

    @Provides
    @Singleton
    @JvmSuppressWildcards fun provideCachedWallets(
        walletRepository: WalletRepository,
        @ApplicationScope scope: CoroutineScope
    ): StateFlow<List<Wallet>> =
        walletRepository.getEnabledWallets().stateIn(scope, SharingStarted.Eagerly, emptyList())

    @Provides
    @Singleton
    @JvmSuppressWildcards fun provideCachedCategoryConfigs(
        categoryConfigRepository: com.palmnote.domain.repository.CategoryConfigRepository,
        @ApplicationScope scope: CoroutineScope
    ): StateFlow<List<CategoryConfig>> =
        categoryConfigRepository.getAllCategories().stateIn(scope, SharingStarted.Eagerly, emptyList())

    @Provides
    @Singleton
    @JvmSuppressWildcards fun provideCachedAccountBooks(
        accountBookRepository: com.palmnote.domain.repository.AccountBookRepository,
        @ApplicationScope scope: CoroutineScope
    ): StateFlow<List<AccountBook>> =
        accountBookRepository.getAllBooks().stateIn(scope, SharingStarted.Eagerly, emptyList())
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(
        @ApplicationContext context: Context,
        dbKeyStore: DbKeyStore
    ): AppDatabase {
        val factory = EncryptedOpenHelperFactory(context, dbKeyStore)
        return Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.DATABASE_NAME)
            .openHelperFactory(factory)
            .addMigrations(
                com.palmnote.data.db.migration.MIGRATION_1_2,
                com.palmnote.data.db.migration.MIGRATION_2_3,
                com.palmnote.data.db.migration.MIGRATION_3_4,
                com.palmnote.data.db.migration.MIGRATION_4_5,
                com.palmnote.data.db.migration.Migration5To6(
                    context.getDatabasePath(com.palmnote.feature.vault.VaultDatabase.DATABASE_NAME).absolutePath,
                    dbKeyStore.getOrCreateKey()
                ),
                com.palmnote.data.db.migration.MIGRATION_6_7,
                com.palmnote.data.db.migration.MIGRATION_7_8,
                com.palmnote.data.db.migration.MIGRATION_8_9,
                com.palmnote.data.db.migration.MIGRATION_9_10,
                com.palmnote.data.db.migration.MIGRATION_10_11,
                com.palmnote.data.db.migration.MIGRATION_11_12,
                com.palmnote.data.db.migration.MIGRATION_12_13,
                com.palmnote.data.db.migration.MIGRATION_13_14,
                com.palmnote.data.db.migration.MIGRATION_14_15,
                com.palmnote.data.db.migration.MIGRATION_15_16,
                com.palmnote.data.db.migration.MIGRATION_16_17,
                com.palmnote.data.db.migration.MIGRATION_17_18,
                com.palmnote.data.db.migration.MIGRATION_18_19,
                com.palmnote.data.db.migration.MIGRATION_19_20,
                com.palmnote.data.db.migration.MIGRATION_20_21,
                com.palmnote.data.db.migration.MIGRATION_21_22,
                com.palmnote.data.db.migration.MIGRATION_22_23,
                com.palmnote.data.db.migration.MIGRATION_23_24,
                com.palmnote.data.db.migration.MIGRATION_24_25,
                com.palmnote.data.db.migration.MIGRATION_25_26,
                com.palmnote.data.db.migration.MIGRATION_26_27,
                com.palmnote.data.db.migration.MIGRATION_27_28,
                com.palmnote.data.db.migration.MIGRATION_28_29,
                com.palmnote.data.db.migration.MIGRATION_29_30,
                com.palmnote.data.db.migration.MIGRATION_30_31
            )
            .addCallback(object : androidx.room.RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    super.onCreate(db)
                    // yearMonth 自动生成触发器（bills_fts 全文索引已清退，见 MIGRATION_7_8 注释）
                    com.palmnote.data.db.createBillTriggers(db)
                }

                override fun onOpen(db: SupportSQLiteDatabase) {
                    super.onOpen(db)
                    // SQLCipher 的 execSQL 不支持返回结果行的语句，PRAGMA 需走 query 路径
                    db.query("PRAGMA journal_mode = WAL").close()
                    db.query("PRAGMA synchronous = NORMAL").close()
                    db.query("PRAGMA cache_size = -20000").close()
                    db.query("PRAGMA temp_store = MEMORY").close()
                }
            })
            .build()
    }

    @Provides fun provideAssetDao(db: AppDatabase): AssetDao = db.assetDao()
    @Provides fun provideBillDao(db: AppDatabase): BillDao = db.billDao()
    @Provides fun provideAnniversaryDao(db: AppDatabase): AnniversaryDao = db.anniversaryDao()
    @Provides fun provideMomentDao(db: AppDatabase): MomentDao = db.momentDao()
    @Provides fun provideCategoryMappingDao(db: AppDatabase): CategoryMappingDao = db.categoryMappingDao()
    @Provides fun provideUsageRecordDao(db: AppDatabase): UsageRecordDao = db.usageRecordDao()
    @Provides fun provideBudgetDao(db: AppDatabase): BudgetDao = db.budgetDao()
    @Provides fun provideRecurringTemplateDao(db: AppDatabase): RecurringTemplateDao = db.recurringTemplateDao()
    @Provides fun provideRecurringTransferDao(db: AppDatabase): RecurringTransferDao = db.recurringTransferDao()
    @Provides fun provideCategoryConfigDao(db: AppDatabase): CategoryConfigDao = db.categoryConfigDao()
    @Provides fun provideCustomTagDao(db: AppDatabase): CustomTagDao = db.customTagDao()
    @Provides fun provideWalletDao(db: AppDatabase): WalletDao = db.walletDao()
    @Provides fun provideAccountBookDao(db: AppDatabase): AccountBookDao = db.accountBookDao()
    @Provides fun providePlanListDao(db: AppDatabase): PlanListDao = db.planListDao()
    @Provides fun providePlanListItemDao(db: AppDatabase): PlanListItemDao = db.planListItemDao()
    @Provides fun providePlanDao(db: AppDatabase): PlanDao = db.planDao()
    @Provides fun provideLifeTemplateDao(db: AppDatabase): LifeTemplateDao = db.lifeTemplateDao()
    @Provides fun provideLifeItemDao(db: AppDatabase): LifeItemDao = db.lifeItemDao()
    @Provides fun provideCrossLinkDao(db: AppDatabase): CrossLinkDao = db.crossLinkDao()
    @Provides fun provideAchievementDao(db: AppDatabase): AchievementDao = db.achievementDao()
    @Provides fun provideLifeReportDao(db: AppDatabase): LifeReportDao = db.lifeReportDao()
    @Provides fun provideLegacyDao(db: AppDatabase): LegacyDao = db.legacyDao()
    @Provides fun provideFocusRecordDao(db: AppDatabase): FocusRecordDao = db.focusRecordDao()
    @Provides fun provideTodoItemDao(db: AppDatabase): TodoItemDao = db.todoItemDao()
    @Provides fun provideMoodDiaryDao(db: AppDatabase): MoodDiaryDao = db.moodDiaryDao()
    @Provides fun provideLifeMomentDao(db: AppDatabase): LifeMomentDao = db.lifeMomentDao()
    @Provides fun provideFieldValueDao(db: AppDatabase): FieldValueDao = db.fieldValueDao()
    @Provides fun provideBillRecycleBinDao(db: AppDatabase): BillRecycleBinDao = db.billRecycleBinDao()
    @Provides fun provideAssetRecycleBinDao(db: AppDatabase): AssetRecycleBinDao = db.assetRecycleBinDao()
    @Provides fun provideLifeRecycleBinDao(db: AppDatabase): LifeRecycleBinDao = db.lifeRecycleBinDao()
    @Provides fun provideExchangeRateDao(db: AppDatabase): com.palmnote.data.db.dao.ExchangeRateDao = db.exchangeRateDao()
}

@Module
@InstallIn(SingletonComponent::class)
object VaultDatabaseModule {

    @Provides
    @Singleton
    fun provideVaultRepository(
        dao: com.palmnote.feature.vault.VaultDao,
        keyManager: com.palmnote.feature.vault.VaultKeyManager
    ): com.palmnote.feature.vault.VaultRepository =
        com.palmnote.feature.vault.VaultRepositoryImpl(dao, keyManager)

    @Provides
    @Singleton
    fun provideVaultDatabase(
        @ApplicationContext context: Context,
        dbKeyStore: DbKeyStore
    ): com.palmnote.feature.vault.VaultDatabase {
        val factory = EncryptedOpenHelperFactory(context, dbKeyStore)
        return Room.databaseBuilder(
            context,
            com.palmnote.feature.vault.VaultDatabase::class.java,
            com.palmnote.feature.vault.VaultDatabase.DATABASE_NAME
        )
            .openHelperFactory(factory)
            .addMigrations(
                com.palmnote.feature.vault.MigrationV1ToV2,
                com.palmnote.feature.vault.MigrationV2ToV3,
                com.palmnote.feature.vault.MigrationV3ToV4
            )
            .build()
    }

    @Provides
    fun provideVaultDao(db: com.palmnote.feature.vault.VaultDatabase): com.palmnote.feature.vault.VaultDao =
        db.vaultDao()
}

@Module
@InstallIn(SingletonComponent::class)
object RepositoryModule {

    @Provides @Singleton
    fun provideAssetRepository(
        dao: AssetDao,
        assetRecycleBinDao: AssetRecycleBinDao,
        appDatabase: AppDatabase,
        eventBus: com.palmnote.domain.event.EventBus
    ,
        preferencesManager: com.palmnote.data.datastore.PreferencesManager
    ): AssetRepository =
        AssetRepositoryImpl(dao, assetRecycleBinDao, appDatabase, eventBus, preferencesManager)

    @Provides @Singleton
    fun provideBillRepository(
        dao: BillDao,
        walletDao: WalletDao,
        recycleBinDao: BillRecycleBinDao,
        appDatabase: AppDatabase,
        accountBookDao: AccountBookDao,
        preferencesManager: com.palmnote.data.datastore.PreferencesManager
    ): BillRepository =
        BillRepositoryImpl(dao, walletDao, recycleBinDao, appDatabase, accountBookDao, preferencesManager)

    @Provides @Singleton
    fun provideRecurringTransferRepository(
        dao: RecurringTransferDao,
        walletDao: WalletDao,
        billDao: BillDao,
        appDatabase: AppDatabase
    ): com.palmnote.domain.repository.RecurringTransferRepository =
        com.palmnote.data.repository.RecurringTransferRepositoryImpl(dao, walletDao, billDao, appDatabase)

    @Provides @Singleton
    fun provideBudgetRepository(
        dao: BudgetDao,
        billDao: BillDao,
        accountBookDao: AccountBookDao,
        appDatabase: AppDatabase,
        preferencesManager: com.palmnote.data.datastore.PreferencesManager
    ): BudgetRepository =
        BudgetRepositoryImpl(dao, billDao, accountBookDao, appDatabase, preferencesManager)

    @Provides @Singleton
    fun provideAnniversaryRepository(dao: AnniversaryDao): AnniversaryRepository =
        AnniversaryRepositoryImpl(dao)

    @Provides @Singleton
    fun provideMomentRepository(dao: MomentDao): MomentRepository =
        MomentRepositoryImpl(dao)

    @Provides @Singleton
    fun provideCategoryConfigRepository(
        @ApplicationContext context: Context,
        dao: CategoryConfigDao,
        customTagDao: CustomTagDao,
        appDatabase: AppDatabase,
        preferencesManager: com.palmnote.data.datastore.PreferencesManager
    ): CategoryConfigRepository =
        CategoryConfigRepositoryImpl(context, dao, customTagDao, appDatabase, preferencesManager)

    @Provides @Singleton
    fun provideCategoryMappingRepository(dao: CategoryMappingDao): CategoryMappingRepository =
        CategoryMappingRepositoryImpl(dao)

    @Provides @Singleton
    fun provideUsageRecordRepository(dao: UsageRecordDao): UsageRecordRepository =
        UsageRecordRepositoryImpl(dao)

    @Provides @Singleton
    fun provideWalletRepository(
        dao: WalletDao,
        billRepository: BillRepository,
        appDatabase: AppDatabase,
        @ApplicationContext context: Context,
        eventBus: com.palmnote.domain.event.EventBus,
        preferencesManager: com.palmnote.data.datastore.PreferencesManager,
        exchangeRateDao: com.palmnote.data.db.dao.ExchangeRateDao
    ): WalletRepository =
        WalletRepositoryImpl(
            dao, billRepository, appDatabase, context, eventBus, preferencesManager, exchangeRateDao
        )

    @Provides @Singleton
    fun provideAccountBookRepository(
        dao: AccountBookDao,
        billRepository: BillRepository,
        appDatabase: AppDatabase,
        @ApplicationContext context: Context,
        preferencesManager: com.palmnote.data.datastore.PreferencesManager
    ): AccountBookRepository =
        AccountBookRepositoryImpl(dao, billRepository, appDatabase, context, preferencesManager)

    @Provides @Singleton
    fun providePlanListRepository(
        planListDao: PlanListDao,
        planListItemDao: PlanListItemDao
    ): PlanListRepository =
        PlanListRepositoryImpl(planListDao, planListItemDao)

    @Provides @Singleton
    fun providePlanRepository(dao: PlanDao): PlanRepository =
        PlanRepositoryImpl(dao)

    @Provides @Singleton
    fun provideMoodDiaryRepository(dao: MoodDiaryDao): MoodDiaryRepository =
        MoodDiaryRepositoryImpl(dao)

    @Provides @Singleton
    fun provideLifeMomentRepository(dao: LifeMomentDao): LifeMomentRepository =
        LifeMomentRepositoryImpl(dao)

    @Provides @Singleton
    fun provideLifeTemplateRepository(
        dao: LifeTemplateDao,
        itemDao: LifeItemDao,
        fieldValueDao: FieldValueDao,
        recycleBinDao: LifeRecycleBinDao,
        appDatabase: AppDatabase,
        @ApplicationContext context: Context
    ): LifeTemplateRepository =
        LifeTemplateRepositoryImpl(dao, itemDao, fieldValueDao, recycleBinDao, appDatabase, context)

    @Provides @Singleton
    fun provideLifeItemRepository(
        dao: LifeItemDao,
        fieldValueDao: FieldValueDao,
        appDatabase: AppDatabase,
        templateRepo: LifeTemplateRepository,
        preferences: PreferencesManager,
        eventBus: com.palmnote.domain.event.EventBus,
        recycleBinDao: LifeRecycleBinDao,
        @ApplicationContext context: Context
    ): LifeItemRepository =
        LifeItemRepositoryImpl(dao, fieldValueDao, appDatabase, templateRepo, preferences, eventBus, recycleBinDao, context)

    @Provides @Singleton
    fun provideCrossLinkRepository(dao: CrossLinkDao): CrossLinkRepository =
        CrossLinkRepositoryImpl(dao)

    @Provides @Singleton
    fun provideAchievementRepository(dao: AchievementDao): AchievementRepository =
        AchievementRepositoryImpl(dao)

    @Provides @Singleton
    fun provideFocusRecordRepository(dao: FocusRecordDao): FocusRecordRepository =
        FocusRecordRepositoryImpl(dao)

    @Provides @Singleton
    fun provideLifeReportRepository(dao: LifeReportDao): LifeReportRepository =
        LifeReportRepositoryImpl(dao)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class EventModule {
    @Binds @Singleton
    abstract fun bindEventBus(impl: com.palmnote.data.event.EventBusImpl): com.palmnote.domain.event.EventBus

    @Binds @IntoSet @Singleton
    abstract fun bindTriggerConsumer(impl: com.palmnote.data.event.TriggerEventConsumer): com.palmnote.domain.event.EventConsumer

    @Binds @IntoSet @Singleton
    abstract fun bindWidgetRefreshConsumer(impl: com.palmnote.data.event.WidgetRefreshConsumer): com.palmnote.domain.event.EventConsumer
}
