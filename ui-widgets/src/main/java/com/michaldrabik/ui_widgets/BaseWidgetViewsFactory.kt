package com.michaldrabik.ui_widgets

import android.content.Context
import android.os.Build
import android.os.Parcel
import android.view.View.GONE
import android.view.View.VISIBLE
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import androidx.annotation.RequiresApi
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.michaldrabik.ui_base.utilities.extensions.dimenToPx
import com.michaldrabik.ui_model.Image
import com.michaldrabik.ui_model.ImageStatus

abstract class BaseWidgetViewsFactory(
  protected val context: Context,
) : RemoteViewsService.RemoteViewsFactory {

  companion object {
    private const val MAX_COLLECTION_PARCEL_BYTES = 750_000
    private const val BITMAP_BYTES_PER_PIXEL = 4

    // System rejects widgets whose bitmaps exceed 6 bytes per screen pixel.
    private const val MAX_BITMAP_BYTES_PER_SCREEN_PIXEL = 5
  }

  private val imageCorner by lazy { context.dimenToPx(R.dimen.mediaTileCorner) }
  private val imageWidth by lazy { context.dimenToPx(R.dimen.widgetImageWidth) }
  private val imageHeight by lazy { context.dimenToPx(R.dimen.widgetImageHeight) }

  private var arePostersRequested = false

  protected abstract fun loadItems()

  protected abstract fun loadMissingPosters()

  final override fun onDataSetChanged() {
    arePostersRequested = false
    try {
      loadItems()
    } catch (_: InterruptedException) {
      Thread.currentThread().interrupt()
    }
  }

  @RequiresApi(Build.VERSION_CODES.S)
  fun createCollectionItems(): RemoteViews.RemoteCollectionItems {
    onDataSetChanged()

    val builder = RemoteViews.RemoteCollectionItems
      .Builder()
      .setHasStableIds(hasStableIds())
      .setViewTypeCount(viewTypeCount)

    val sizeParcel = Parcel.obtain()
    try {
      for (position in 0 until minOf(count, getMaxCollectionSize())) {
        val view = getViewAt(position)
        view.writeToParcel(sizeParcel, 0)
        if (sizeParcel.dataSize() > MAX_COLLECTION_PARCEL_BYTES) break
        builder.addItem(getItemId(position), view)
      }
    } finally {
      sizeParcel.recycle()
    }

    return builder.build()
  }

  protected fun RemoteViews.setPoster(
    image: Image,
    imageViewId: Int,
    placeholderViewId: Int,
  ) {
    val bitmap = if (image.status == ImageStatus.AVAILABLE) loadCachedBitmap(image.fullFileUrl) else null
    if (bitmap != null) {
      setImageViewBitmap(imageViewId, bitmap)
      setViewVisibility(imageViewId, VISIBLE)
      setViewVisibility(placeholderViewId, GONE)
      return
    }

    setViewVisibility(imageViewId, GONE)
    setViewVisibility(placeholderViewId, VISIBLE)
    if (image.status != ImageStatus.UNAVAILABLE && !arePostersRequested) {
      arePostersRequested = true
      loadMissingPosters()
    }
  }

  private fun loadCachedBitmap(url: String) =
    runCatching {
      Glide
        .with(context)
        .asBitmap()
        .onlyRetrieveFromCache(true)
        .load(url)
        .transform(CenterCrop(), RoundedCorners(imageCorner))
        .submit(imageWidth, imageHeight)
        .get()
    }.getOrNull()

  private fun getMaxCollectionSize(): Int {
    val metrics = context.resources.displayMetrics
    val maxBytes = metrics.widthPixels * metrics.heightPixels * MAX_BITMAP_BYTES_PER_SCREEN_PIXEL
    return maxBytes / (imageWidth * imageHeight * BITMAP_BYTES_PER_PIXEL)
  }

  override fun getLoadingView() = RemoteViews(context.packageName, R.layout.widget_loading_item)

  override fun hasStableIds() = true

  override fun onCreate() = Unit

  override fun onDestroy() = Unit
}
