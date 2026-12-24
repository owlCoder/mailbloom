package com.stative.mailbloom.di

import com.stative.mailbloom.BuildConfig
import com.stative.mailbloom.auth.MicrosoftClientId
import com.stative.mailbloom.auth.OAuthStore
import com.stative.mailbloom.security.CredentialStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object AuthModule {

    @Provides
    @MicrosoftClientId
    fun provideMicrosoftClientId(): String = BuildConfig.MS_CLIENT_ID

    @Provides
    fun provideOAuthStore(store: CredentialStore): OAuthStore = store
}
