package com.av.movie

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import com.av.movie.core.image.MovieImageLoaderFactory
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class AVMovieApplication : Application(), SingletonImageLoader.Factory {

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        MovieImageLoaderFactory.create(context)
}