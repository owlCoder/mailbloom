package com.stative.mailbloom.di

import com.stative.mailbloom.discovery.HttpsClient
import com.stative.mailbloom.discovery.MxResolver
import com.stative.mailbloom.discovery.ServerProber
import com.stative.mailbloom.discovery.SocketServerProber
import com.stative.mailbloom.discovery.SystemMxResolver
import com.stative.mailbloom.discovery.UrlConnectionHttpsClient
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Network seams of server discovery (and, for [HttpsClient], Microsoft sign-in). */
@Module
@InstallIn(SingletonComponent::class)
abstract class DiscoveryModule {

    @Binds
    abstract fun bindHttpsClient(impl: UrlConnectionHttpsClient): HttpsClient

    @Binds
    abstract fun bindMxResolver(impl: SystemMxResolver): MxResolver

    @Binds
    abstract fun bindServerProber(impl: SocketServerProber): ServerProber
}
