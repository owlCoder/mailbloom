package com.stative.mailbloom.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import com.stative.mailbloom.data.repository.AccountRepository
import com.stative.mailbloom.data.repository.DefaultAccountRepository
import com.stative.mailbloom.data.repository.DefaultMailSyncGateway
import com.stative.mailbloom.data.repository.MailRepository
import com.stative.mailbloom.data.repository.MailSyncGateway
import com.stative.mailbloom.data.repository.RoomMailRepository
import javax.inject.Singleton

/**
 * Binds [MailRepository] to its Room-backed implementation for injection into the four UI
 * ViewModels (Inbox/Detail/Compose/Search), and [MailSyncGateway] to the real IMAP/SMTP-backed
 * [DefaultMailSyncGateway] (replaces the earlier `NoOpMailSyncGateway` placeholder now that the
 * protocol/sync layer exists).
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindMailRepository(impl: RoomMailRepository): MailRepository

    @Binds
    @Singleton
    abstract fun bindMailSyncGateway(impl: DefaultMailSyncGateway): MailSyncGateway

    /** Account CRUD + connection-test facade for Add-Account/Settings — see
     * `data/repository/AccountRepository.kt` for why this is separate from [MailRepository]. */
    @Binds
    @Singleton
    abstract fun bindAccountRepository(impl: DefaultAccountRepository): AccountRepository
}
