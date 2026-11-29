package org.safjran.n64plus.video
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.view.SurfaceHolder
import android.view.SurfaceView
class EmulatorVideoSurface(context: Context) : SurfaceView(context), SurfaceHolder.Callback {
 private val frameLock=Any(); private var frameBitmap:Bitmap?=null; private var frameRect:Rect?=null
 private val paint=Paint(Paint.FILTER_BITMAP_FLAG)
 init { holder.addCallback(this); holder.setFormat(android.graphics.PixelFormat.OPAQUE); setWillNotDraw(true) }
 fun submitXrgb8888(source:IntArray,width:Int,height:Int){
  if(width<=0||height<=0||source.size<width*height)return
  val bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
  bitmap.setPixels(source,0,width,0,0,width,height)
  synchronized(frameLock){val old=frameBitmap;frameBitmap=bitmap;frameRect=Rect(0,0,width,height);if(old!=null&&!old.isRecycled)old.recycle()}
  drawFrame()
 }
 override fun surfaceCreated(holder:SurfaceHolder){drawFrame()}
 override fun surfaceChanged(holder:SurfaceHolder,format:Int,width:Int,height:Int){drawFrame()}
 override fun surfaceDestroyed(holder:SurfaceHolder){}
 private fun drawFrame(){
  if(!holder.surface.isValid)return
  var canvas:Canvas?=null
  try{canvas=holder.lockCanvas();if(canvas!=null)render(canvas)}
  catch(_:Exception){}
  finally{if(canvas!=null)try{holder.unlockCanvasAndPost(canvas)}catch(_:Exception){}}
 }
 private fun render(canvas:Canvas){
  canvas.drawColor(Color.BLACK)
  synchronized(frameLock){val bitmap=frameBitmap?:return;val src=frameRect?:return;if(bitmap.isRecycled)return
   canvas.drawBitmap(bitmap,src,fitRect(src.width(),src.height(),canvas.width,canvas.height),paint)}
 }
 private fun fitRect(sw:Int,sh:Int,tw:Int,th:Int):Rect{
  if(sw<=0||sh<=0||tw<=0||th<=0)return Rect(0,0,tw,th)
  val scale=minOf(tw.toFloat()/sw,th.toFloat()/sh);val w=(sw*scale).toInt().coerceAtLeast(1);val h=(sh*scale).toInt().coerceAtLeast(1)
  val l=(tw-w)/2;val t=(th-h)/2;return Rect(l,t,l+w,t+h)
 }
}