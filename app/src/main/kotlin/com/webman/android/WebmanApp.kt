package com.webman.android

import android.app.Application
import android.content.Context
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.webman.android.di.AppContainer

class WebmanApp : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    /** Faz `AsyncImage` usar o ImageLoader compartilhado (mesmo OkHttp e cache de capas). */
    override fun newImageLoader(): ImageLoader = container.imageLoader
}

/** Atalho: `context.appContainer`. */
val Context.appContainer: AppContainer
    get() = (applicationContext as WebmanApp).container
