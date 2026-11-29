package org.safjran.n64plus.video
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.media.AudioTrack
import android.media.AudioFormat
import android.media.AudioManager
import java.util.concurrent.atomic.AtomicLong

/** Surface renderer with explicit surface, conversion and presentation diagnostics. */
class EmulatorVideoSurface(context: Context) : SurfaceView(context), SurfaceHolder.Callback {
 private val lock=Any()
 private val drawLock=Any()
 private var bitmap:Bitmap?=null
 @Volatile private var surfaceReady=false
 @Volatile private var surfaceWidth=0
 @Volatile private var surfaceHeight=0
 private val paint=Paint(Paint.FILTER_BITMAP_FLAG)
 private val submitted=AtomicLong(0)
 private val presented=AtomicLong(0)
 private val failed=AtomicLong(0)
 private var audioTrack:AudioTrack?=null
 @Volatile private var lastError="none"
 @Volatile private var lastFrameSize="none"
 init { holder.addCallback(this); holder.setFormat(android.graphics.PixelFormat.OPAQUE); setWillNotDraw(true) }
 fun submitAudioSamples(samples:ShortArray) {
  try { synchronized(this) {
   if(audioTrack==null) {
    val min=AudioTrack.getMinBufferSize(32000,AudioFormat.CHANNEL_OUT_STEREO,AudioFormat.ENCODING_PCM_16BIT)
    audioTrack=AudioTrack(AudioManager.STREAM_MUSIC,32000,AudioFormat.CHANNEL_OUT_STEREO,AudioFormat.ENCODING_PCM_16BIT,min.coerceAtLeast(4096),AudioTrack.MODE_STREAM)
    audioTrack?.play()
   }
   audioTrack?.write(samples,0,samples.size,AudioTrack.WRITE_BLOCKING)
  }} catch(t:Throwable){lastError="audio: ${t.message}"}
 }
 fun stopAudio(){ synchronized(this) { try{audioTrack?.pause();audioTrack?.flush();audioTrack?.release()}catch(_:Throwable){};audioTrack=null } }
 fun submitXrgb8888(source:IntArray,width:Int,height:Int) {
  if(width<=0||height<=0||width>4096||height>4096||source.size<width.toLong()*height.toLong()){lastError="invalid frame dimensions/data: $width x $height";failed.incrementAndGet();return}
  try {
   val b=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
   b.setPixels(source,0,width,0,0,width,height)
   synchronized(lock){val old=bitmap;bitmap=b;if(old!=null&&!old.isRecycled)old.recycle()}
   submitted.incrementAndGet();lastFrameSize="$width x $height";drawFrame()
  } catch(t:Throwable){lastError="frame conversion: ${t.javaClass.simpleName}: ${t.message}";failed.incrementAndGet()}
 }
 fun submitTestPattern(){
  val w=320;val h=240;val pixels=IntArray(w*h)
  val colors=intArrayOf(Color.RED,Color.GREEN,Color.BLUE,Color.WHITE,Color.BLACK,Color.MAGENTA)
  for(y in 0 until h) for(x in 0 until w) {
   val c=colors[(x/(w/colors.size)).coerceAtMost(colors.size-1)]
   pixels[y*w+x]=c or 0xFF000000.toInt()
  }
  submitXrgb8888(pixels,w,h)
 }
 fun diagnostics()="surface=$surfaceReady ${surfaceWidth}x${surfaceHeight}; submitted=${submitted.get()}; presented=${presented.get()}; errors=${failed.get()}; frame=$lastFrameSize; lastError=$lastError"
 override fun surfaceCreated(holder:SurfaceHolder){surfaceReady=true;drawFrame()}
 override fun surfaceChanged(holder:SurfaceHolder,format:Int,width:Int,height:Int){surfaceReady=true;surfaceWidth=width;surfaceHeight=height;drawFrame()}
 override fun surfaceDestroyed(holder:SurfaceHolder){surfaceReady=false}
 private fun drawFrame()=synchronized(drawLock) {
  if(!surfaceReady||!holder.surface.isValid)return@synchronized
  var canvas:Canvas?=null
  try {
   canvas=holder.lockCanvas()
   if(canvas==null){lastError="lockCanvas returned null";failed.incrementAndGet();return@synchronized}
   canvas.drawColor(Color.BLACK)
   synchronized(lock){val b=bitmap;if(b!=null&&!b.isRecycled)canvas.drawBitmap(b,null,fitRect(b.width,b.height,canvas.width,canvas.height),paint)}
   holder.unlockCanvasAndPost(canvas);canvas=null;presented.incrementAndGet();lastError="none"
  } catch(t:Throwable){lastError="draw/post: ${t.javaClass.simpleName}: ${t.message}";failed.incrementAndGet()}
  finally{if(canvas!=null)try{holder.unlockCanvasAndPost(canvas)}catch(t:Throwable){lastError="unlock/post: ${t.message}";failed.incrementAndGet()}}
 }
 private fun fitRect(sw:Int,sh:Int,tw:Int,th:Int):Rect {
  if(sw<=0||sh<=0||tw<=0||th<=0)return Rect(0,0,tw,th)
  val scale=minOf(tw.toFloat()/sw,th.toFloat()/sh)
  val w=(sw*scale).toInt().coerceAtLeast(1);val h=(sh*scale).toInt().coerceAtLeast(1)
  return Rect((tw-w)/2,(th-h)/2,(tw-w)/2+w,(th-h)/2+h)
 }
}